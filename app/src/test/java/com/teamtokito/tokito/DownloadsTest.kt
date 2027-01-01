package com.teamtokito.tokito

import com.teamtokito.tokito.models.DownloadWorker
import com.teamtokito.tokito.models.Pack
import com.teamtokito.tokito.models.onnxMetadata
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DownloadsTest {
    @Test fun everyFileIsPinnedToOneVersionAndHash() {
        for (pack in Pack.entries) for (file in pack.files) {
            assertTrue(file.url, Regex("https://huggingface\\.co/[^/]+/[^/]+/resolve/[0-9a-f]{40}/.+").matches(file.url))
            assertTrue(file.name, Regex("[0-9a-f]{64}").matches(file.sha256) && file.bytes > 0)
        }
        assertEquals("no two files share a place", Pack.entries.sumOf { it.files.size }, Pack.entries.flatMap { p -> p.files.map { p.dir + it.name } }.toSet().size)
    }

    @Test fun metadataIsAProtobufEntryOfKeyAndValue() =
        assertArrayEquals(byteArrayOf(0x72, 8, 0x0A, 1, 'k'.code.toByte(), 0x12, 3, 'a'.code.toByte(), 'b'.code.toByte(), 'c'.code.toByte()), onnxMetadata("k" to "abc"))

    @Test fun hashOfAFile() {
        val file = File.createTempFile("pack", ".bin").apply { writeText("abc"); deleteOnExit() }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", DownloadWorker.sha256(file))
    }

    /** Someone who has the AI of 1.5.0 keeps it until the new one is there. */
    @Test fun theOldModelWorksUntilTheNewOneArrives() {
        val dir = java.nio.file.Files.createTempDirectory("models").toFile()
        fun make(name: String, bytes: Long) = java.io.RandomAccessFile(java.io.File(dir, name), "rw").use { it.setLength(bytes) }
        val id = com.teamtokito.tokito.models.ModelCatalog.ID_QWEN
        fun installed() = com.teamtokito.tokito.models.ModelCatalog.isInstalledInDir(dir, id)
        fun name() = com.teamtokito.tokito.models.ModelCatalog.resolveModelFile(dir, id).name
        try {
            org.junit.Assert.assertFalse(installed())
            make("qwen3.5-0.8b-mixed48.litertlm", 486_539_264L)
            org.junit.Assert.assertTrue(installed())
            val new = com.teamtokito.tokito.models.Pack.Ai.files.single()
            make(new.name, new.bytes)
            org.junit.Assert.assertTrue(installed())
            org.junit.Assert.assertEquals(new.name, name())
        } finally { dir.deleteRecursively() }
    }
}
