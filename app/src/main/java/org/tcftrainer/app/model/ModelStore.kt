package org.tcftrainer.app.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

/** Copies or promotes models into app-private storage so native engines receive stable paths. */
class ModelStore(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val modelDirectory = File(appContext.noBackupFilesDir, "models").apply { mkdirs() }

    /** Run filesystem recovery on an IO dispatcher before presenting the installed-model list. */
    suspend fun prepare() = withContext(Dispatchers.IO) {
        recoverInterruptedImports()
    }

    fun installed(kind: ModelKind): InstalledModel? {
        val file = File(modelDirectory, kind.fileName)
        return if (ModelFileValidator.isValid(file, kind)) InstalledModel(kind, file, file.length()) else null
    }

    fun allInstalled(): List<InstalledModel> = ModelKind.entries.mapNotNull(::installed)

    /** App-private staging path. Its final extension remains recognizable by the format validator. */
    fun downloadStagingFile(entry: ModelCatalogEntry): File {
        require(CuratedModelCatalog.isCurated(entry)) { "Modèle absent du catalogue vérifié." }
        return File(modelDirectory, entry.partialFileName)
    }

    fun availableModelStorageBytes(): Long = modelDirectory.usableSpace

    suspend fun importModel(uri: Uri, kind: ModelKind): InstalledModel = withContext(Dispatchers.IO) {
        recoverInterruptedImports()
        val displayName = queryDisplayName(uri).orEmpty()
        installFromStream(kind, displayName) {
            resolver.openInputStream(uri) ?: error("Impossible d'ouvrir le fichier sélectionné.")
        }
    }

    /** Verify the curated hash, validate format, then atomically promote the private staged file. */
    suspend fun installDownloadedModel(entry: ModelCatalogEntry, sourceFile: File): InstalledModel =
        withContext(Dispatchers.IO) {
            require(CuratedModelCatalog.isCurated(entry)) { "Ce modèle ne fait pas partie du catalogue vérifié." }
            val expectedStagingFile = downloadStagingFile(entry).canonicalFile
            require(sourceFile.canonicalFile == expectedStagingFile) {
                "Le fichier téléchargé ne provient pas du stockage temporaire privé de l'application."
            }
            recoverInterruptedImports()
            require(ModelFileValidator.isValid(sourceFile, entry.kind)) {
                "Le fichier téléchargé ne correspond pas au format ${entry.kind.title}."
            }
            val actualSha256 = ModelFileValidator.sha256(sourceFile)
            require(actualSha256.equals(entry.sha256, ignoreCase = true)) {
                sourceFile.delete()
                "La vérification SHA-256 a échoué. Le fichier téléchargé a été supprimé; réessaie."
            }
            promoteValidatedFile(sourceFile, entry.kind)
        }

    suspend fun remove(kind: ModelKind) = withContext(Dispatchers.IO) {
        recoverInterruptedImports()
        val filesToRemove = buildList {
            add(File(modelDirectory, kind.fileName))
            add(File(modelDirectory, kind.backupFileName))
            add(File(modelDirectory, kind.temporaryFileName))
            CuratedModelCatalog.entriesFor(kind).forEach { add(downloadStagingFile(it)) }
        }
        filesToRemove.forEach { file ->
            check(!file.exists() || file.delete()) { "Impossible de supprimer ${kind.title} du stockage local." }
        }
        Unit
    }

    private fun installFromStream(
        kind: ModelKind,
        displayName: String,
        openSource: () -> InputStream,
    ): InstalledModel {
        require(kind.acceptsSourceName(displayName)) {
            when (kind) {
                ModelKind.CHAT -> "Choisis un modèle de conversation au format .gguf."
                ModelKind.WHISPER -> "Choisis un modèle Whisper multilingue : ggml-base.bin, ggml-small.bin ou ggml-tiny.bin. Les modèles .en sont réservés à l'anglais."
            }
        }
        val temporary = File(modelDirectory, kind.temporaryFileName)
        temporary.delete()
        try {
            FileOutputStream(temporary).use { output ->
                openSource().use { input ->
                    // 1 MiB buffered copy avoids many tiny writes for 1–2 GiB model files.
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    var copiedBytes = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        copiedBytes += count
                        require(copiedBytes <= kind.maximumBytes) {
                            "Le fichier dépasse la taille maximale autorisée pour ${kind.title}."
                        }
                        require(modelDirectory.usableSpace >= count + MINIMUM_FREE_SPACE_BYTES) {
                            "L'espace libre est insuffisant pour importer ce modèle. Libère de l'espace puis réessaie."
                        }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            require(ModelFileValidator.isValid(temporary, kind)) {
                when (kind) {
                    ModelKind.CHAT -> "Ce fichier ne semble pas être un modèle GGUF valide."
                    ModelKind.WHISPER -> "Ce fichier ne semble pas être un modèle Whisper GGML valide."
                }
            }
            promoteValidatedFile(temporary, kind)
        } catch (error: Throwable) {
            temporary.delete()
            restoreBackupIfNeeded(kind)
            throw error
        }
    }

    private fun promoteValidatedFile(source: File, kind: ModelKind): InstalledModel {
        val destination = File(modelDirectory, kind.fileName)
        val backup = File(modelDirectory, kind.backupFileName)
        if (backup.exists() && !destination.exists()) backup.renameTo(destination)
        if (backup.exists() && destination.exists()) backup.delete()

        if (destination.exists() && !destination.renameTo(backup)) {
            error("Impossible de remplacer le modèle déjà installé.")
        }
        if (!source.renameTo(destination)) {
            backup.takeIf(File::exists)?.renameTo(destination)
            error("Impossible d'installer le modèle dans le stockage privé.")
        }
        backup.delete()
        return InstalledModel(kind, destination, destination.length())
    }

    private fun restoreBackupIfNeeded(kind: ModelKind) {
        val destination = File(modelDirectory, kind.fileName)
        val backup = File(modelDirectory, kind.backupFileName)
        if (backup.exists() && !destination.exists()) backup.renameTo(destination)
    }

    /** Restore the previous valid model if Android killed the process during an atomic replacement. */
    private fun recoverInterruptedImports() {
        ModelKind.entries.forEach { kind ->
            val destination = File(modelDirectory, kind.fileName)
            val backup = File(modelDirectory, kind.backupFileName)
            val temporary = File(modelDirectory, kind.temporaryFileName)
            val destinationIsValid = ModelFileValidator.isValid(destination, kind)
            val backupIsValid = ModelFileValidator.isValid(backup, kind)
            when {
                !destinationIsValid && backupIsValid -> {
                    destination.delete()
                    backup.renameTo(destination)
                }
                destinationIsValid -> backup.delete()
                else -> backup.delete()
            }
            temporary.delete()
        }
    }

    private fun queryDisplayName(uri: Uri): String? = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (!cursor.moveToFirst()) null else cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
    }

    private companion object {
        const val COPY_BUFFER_BYTES = 1024 * 1024
        const val MINIMUM_FREE_SPACE_BYTES = 64L * 1024L * 1024L
    }
}
