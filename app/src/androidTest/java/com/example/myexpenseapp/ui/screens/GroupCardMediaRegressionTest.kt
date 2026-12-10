package com.example.myexpenseapp.ui.screens

import android.net.Uri
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.repository.GroupCardMediaRepository
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GroupCardMediaRegressionTest {
    @Test fun galleryPngAndGifKeepTheirOriginalBytes()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val samples=listOf(
            "image/png" to "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl6Lz8AAAAASUVORK5CYII=",
            "image/gif" to "R0lGODlhAQABAIAAAAAAAP///yH5BAAAAAAALAAAAAABAAEAAAIBRAA7")
        samples.forEach { (mime,data)->
            val bytes=Base64.decode(data,Base64.DEFAULT)
            val source=File.createTempFile("gallery-test-", ".image",context.cacheDir).apply {writeBytes(bytes)}
            try {
                val staged=GroupCardMediaRepository.stage(context,Uri.fromFile(source))
                try {
                    assertEquals(mime,staged.mime)
                    assertArrayEquals(bytes,File(staged.path).readBytes())
                    assertEquals(staged.path,GroupCardMediaRepository.file(context,staged.path).absolutePath)
                } finally {File(staged.path).delete()}
            } finally {source.delete()}
        }
    }
    @Test fun brokenGalleryFileIsRejected()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("broken-gallery-", ".png",context.cacheDir).apply {writeText("invalid image")}
        try {
            var rejected=false
            try {GroupCardMediaRepository.stage(context,Uri.fromFile(file))} catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
        } finally {file.delete()}
    }
}
