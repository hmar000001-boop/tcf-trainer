package org.tcftrainer.app.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

/** Progress is based on HTTP content length when the server provides it. */
data class ModelDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long?,
) {
    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { (downloadedBytes.toFloat() / it).coerceIn(0f, 1f) }
}

/**
 * Streams only entries from CuratedModelCatalog directly to app-private model staging files.
 * Partial files are retained after cancellation/network loss and resumed with HTTP Range.
 * Cancellation disconnects an in-flight socket so a stalled read does not keep writing the staging file.
 * No cookies, tokens, arbitrary URLs, inference endpoints or candidate data leave the device.
 */
class ModelDownloader(private val store: ModelStore) {
    fun partialBytes(entry: ModelCatalogEntry): Long = store.downloadStagingFile(entry).length()

    suspend fun download(
        entry: ModelCatalogEntry,
        onProgress: suspend (ModelDownloadProgress) -> Unit,
    ): java.io.File = withContext(Dispatchers.IO) {
        require(CuratedModelCatalog.isCurated(entry)) { "Ce modèle ne fait pas partie du catalogue vérifié." }
        if (!ModelDownloadPolicy.isAllowedUrl(URL(entry.downloadUrl))) {
            throw IOException("La source de téléchargement n'est pas autorisée.")
        }
        require(entry.kind.acceptsSourceName(entry.fileName)) {
            "Le nom du fichier ne correspond pas au type de modèle attendu."
        }
        require(entry.sha256.matches(SHA256_PATTERN)) { "Le catalogue contient une empreinte SHA-256 invalide." }

        val destination = store.downloadStagingFile(entry)
        val existingBytes = destination.length()
        require(existingBytes <= entry.kind.maximumBytes) {
            destination.delete()
            "Le téléchargement partiel dépasse la taille maximale autorisée."
        }
        val estimatedRemainingBytes = (entry.approximateBytes - existingBytes).coerceAtLeast(0L)
        require(store.availableModelStorageBytes() >= estimatedRemainingBytes + MINIMUM_FREE_SPACE_BYTES) {
            "L'espace libre est insuffisant pour commencer ce téléchargement. Libère de l'espace puis réessaie."
        }

        val cancellationJob = currentCoroutineContext()[Job]
        val openedResponse = openFollowingAllowedRedirects(entry, existingBytes, cancellationJob)
        val connection = openedResponse.connection

        try {
            val responseCode = openedResponse.responseCode

            // A complete partial file can produce HTTP 416 on resume. Installation below
            // performs the mandatory full SHA-256 check before it can replace any model.
            if (responseCode == HTTP_RANGE_NOT_SATISFIABLE && existingBytes >= entry.kind.minimumBytes) {
                return@withContext destination
            }

            val append = when (responseCode) {
                HTTP_PARTIAL_CONTENT -> {
                    val rangeStart = parseContentRangeStart(connection.getHeaderField("Content-Range"))
                    if (rangeStart != existingBytes) {
                        throw IOException("Le serveur a renvoyé une plage de téléchargement inattendue.")
                    }
                    true
                }
                HttpURLConnection.HTTP_OK -> false
                else -> throw IOException("Hugging Face a répondu avec le code HTTP $responseCode.")
            }

            val offset = if (append) existingBytes else 0L
            val serverTotalBytes = parseContentRangeTotal(connection.getHeaderField("Content-Range"))
                ?: connection.getHeaderFieldLong("Content-Length", -1L)
                    .takeIf { it >= 0L }
                    ?.let { it + offset }
            val progressTotalBytes = serverTotalBytes ?: entry.approximateBytes
            if (serverTotalBytes != null && serverTotalBytes > entry.kind.maximumBytes) {
                destination.delete()
                throw IOException("Le fichier distant dépasse la taille maximale autorisée.")
            }

            var downloadedBytes = offset
            var lastProgressAt = 0L
            onProgress(ModelDownloadProgress(downloadedBytes, progressTotalBytes))
            val responseStream = try {
                connection.inputStream
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                throw error
            }
            responseStream.buffered(BUFFER_SIZE).use { input ->
                FileOutputStream(destination, append).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = try {
                            input.read(buffer)
                        } catch (error: IOException) {
                            // disconnect() from the cancellation hook interrupts a blocked socket read.
                            currentCoroutineContext().ensureActive()
                            throw error
                        }
                        if (count < 0) break
                        if (count == 0) continue
                        downloadedBytes += count
                        if (downloadedBytes > entry.kind.maximumBytes) {
                            destination.delete()
                            throw IOException("Le fichier distant dépasse la taille maximale autorisée.")
                        }
                        if (store.availableModelStorageBytes() < MINIMUM_FREE_SPACE_BYTES) {
                            throw IOException("L'espace libre est presque épuisé. Le téléchargement partiel est conservé.")
                        }
                        output.write(buffer, 0, count)
                        val now = System.nanoTime() / NANOS_PER_MILLISECOND
                        if (now - lastProgressAt >= PROGRESS_INTERVAL_MS) {
                            onProgress(ModelDownloadProgress(downloadedBytes, progressTotalBytes))
                            lastProgressAt = now
                        }
                    }
                    output.flush()
                    output.fd.sync()
                }
            }
            currentCoroutineContext().ensureActive()

            if (downloadedBytes < entry.kind.minimumBytes) {
                throw IOException("Le téléchargement est trop court pour être un modèle valide. Tu peux réessayer.")
            }
            if (serverTotalBytes != null && downloadedBytes != serverTotalBytes) {
                throw IOException("Le téléchargement est incomplet. Les données reçues sont conservées pour reprendre.")
            }
            onProgress(ModelDownloadProgress(downloadedBytes, serverTotalBytes ?: downloadedBytes))
            destination
        } finally {
            openedResponse.cancellationHandle?.dispose()
            connection.disconnect()
        }
    }

    suspend fun deletePartial(entry: ModelCatalogEntry) = withContext(Dispatchers.IO) {
        store.downloadStagingFile(entry).let { file ->
            check(!file.exists() || file.delete()) { "Impossible de supprimer le téléchargement partiel." }
        }
    }

    /** Follow a small number of redirects manually so each destination is checked before access. */
    @OptIn(InternalCoroutinesApi::class)
    private fun openFollowingAllowedRedirects(
        entry: ModelCatalogEntry,
        existingBytes: Long,
        cancellationJob: Job?,
    ): OpenedResponse {
        var target = URL(entry.downloadUrl)
        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            if (!ModelDownloadPolicy.isAllowedUrl(target)) {
                throw IOException("La redirection Hugging Face a mené vers une adresse non autorisée.")
            }
            val connection = (target.openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                useCaches = false
                requestMethod = "GET"
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "TCF-Trainer-Android/3.1")
                if (existingBytes > 0L) setRequestProperty("Range", "bytes=$existingBytes-")
            }
            // A cancellation callback disconnects the socket even if a blocking connect/read is in flight.
            val cancellationHandle: DisposableHandle? = cancellationJob?.invokeOnCompletion(
                onCancelling = true,
                invokeImmediately = true,
            ) { cause ->
                if (cause != null) connection.disconnect()
            }
            val responseCode = try {
                connection.responseCode
            } catch (error: Throwable) {
                cancellationHandle?.dispose()
                connection.disconnect()
                cancellationJob?.ensureActive()
                throw error
            }
            if (!ModelDownloadPolicy.isRedirectStatus(responseCode)) {
                return OpenedResponse(connection, responseCode, cancellationHandle)
            }

            val location = connection.getHeaderField("Location")
            cancellationHandle?.dispose()
            connection.disconnect()
            if (redirectCount == MAX_REDIRECTS) {
                throw IOException("Hugging Face a renvoyé trop de redirections.")
            }
            if (location.isNullOrBlank()) {
                throw IOException("La redirection Hugging Face ne contient aucune destination.")
            }
            target = try {
                URL(target, location)
            } catch (error: Exception) {
                throw IOException("La destination de redirection Hugging Face est invalide.", error)
            }
            if (!ModelDownloadPolicy.isAllowedUrl(target)) {
                throw IOException("La redirection Hugging Face a mené vers une adresse non autorisée.")
            }
        }
        throw IOException("Impossible d'ouvrir le fichier depuis Hugging Face.")
    }

    private data class OpenedResponse(
        val connection: HttpURLConnection,
        val responseCode: Int,
        val cancellationHandle: DisposableHandle?,
    )

    private fun parseContentRangeStart(value: String?): Long {
        val matcher = CONTENT_RANGE_PATTERN.matcher(value.orEmpty())
        if (!matcher.matches()) throw IOException("Le serveur n'a pas fourni une plage de téléchargement valide.")
        return matcher.group(1)?.toLongOrNull()
            ?: throw IOException("La plage de téléchargement est invalide.")
    }

    private fun parseContentRangeTotal(value: String?): Long? {
        val matcher = CONTENT_RANGE_PATTERN.matcher(value.orEmpty())
        if (!matcher.matches()) return null
        return matcher.group(3)?.toLongOrNull()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000
        const val MAX_REDIRECTS = 5
        const val NANOS_PER_MILLISECOND = 1_000_000L
        const val READ_TIMEOUT_MS = 45_000
        const val PROGRESS_INTERVAL_MS = 250L
        const val BUFFER_SIZE = 256 * 1024
        const val MINIMUM_FREE_SPACE_BYTES = 64L * 1024L * 1024L
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
        val CONTENT_RANGE_PATTERN = Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+|\\*)", Pattern.CASE_INSENSITIVE)
        val SHA256_PATTERN = Regex("[0-9a-f]{64}")
    }
}
