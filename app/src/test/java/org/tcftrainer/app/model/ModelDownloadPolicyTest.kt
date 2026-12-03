package org.tcftrainer.app.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URL

class ModelDownloadPolicyTest {
    @Test
    fun acceptsThePinnedHuggingFaceRepositoryUrl() {
        assertTrue(ModelDownloadPolicy.isAllowedUrl(URL("https://huggingface.co/ggml-org/Qwen3-1.7B-GGUF/resolve/revision/model.gguf")))
    }

    @Test
    fun acceptsDocumentedHuggingFaceFileDeliveryHosts() {
        listOf(
            "https://cas-server.xethub.hf.co/reconstruction/abc",
            "https://transfer.xethub.hf.co/download/abc",
            "https://us.aws.cdn.hf.co/objects/abc",
            "https://cdn-lfs-us-1.hf.co/objects/abc",
            "https://cdn-lfs.huggingface.co/objects/abc",
        ).forEach { assertTrue(it, ModelDownloadPolicy.isAllowedUrl(URL(it))) }
    }

    @Test
    fun rejectsPlainHttpAndUntrustedDomains() {
        assertFalse(ModelDownloadPolicy.isAllowedUrl(URL("http://huggingface.co/model")))
        assertFalse(ModelDownloadPolicy.isAllowedUrl(URL("https://huggingface.co.attacker.example/model")))
        assertFalse(ModelDownloadPolicy.isAllowedUrl(URL("https://attacker-hf.co/model")))
    }

    @Test
    fun rejectsUserInfoAndNonStandardPorts() {
        assertFalse(ModelDownloadPolicy.isAllowedUrl(URL("https://user@huggingface.co/model")))
        assertFalse(ModelDownloadPolicy.isAllowedUrl(URL("https://huggingface.co:8443/model")))
    }

    @Test
    fun recognizesOnlyStandardHttpRedirectStatuses() {
        listOf(301, 302, 303, 307, 308).forEach { assertTrue(ModelDownloadPolicy.isRedirectStatus(it)) }
        listOf(200, 206, 400, 401, 404, 416).forEach { assertFalse(ModelDownloadPolicy.isRedirectStatus(it)) }
    }
}
