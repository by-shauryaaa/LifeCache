package com.lifecache.app.ingest

import com.lifecache.app.ingest.MediaStoreIngestor.ImageKind
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaStoreClassifierTest {
    @Test
    fun whatsappSentImageIsClassifiedAsSentNotReceived() {
        assertEquals(
            ImageKind.SENT_CHAT,
            MediaStoreIngestor.classifyImage(
                relPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent/",
                bucket = "Sent",
                name = "IMG-20261208-WA0014.jpg",
            ),
        )
        assertEquals(
            ImageKind.SENT_CHAT,
            MediaStoreIngestor.classifyImage(
                relPath = "WhatsApp/Media/WhatsApp Images/Sent",
                bucket = "WhatsApp Images",
                name = "IMG-20261208-WA0099.jpg",
            ),
        )
    }

    @Test
    fun whatsappReceivedAndPrivateImagesStayReceived() {
        assertEquals(
            ImageKind.RECEIVED_CHAT,
            MediaStoreIngestor.classifyImage(
                relPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/",
                bucket = "WhatsApp Images",
                name = "IMG-20261208-WA0003.jpg",
            ),
        )
        assertEquals(
            ImageKind.RECEIVED_CHAT,
            MediaStoreIngestor.classifyImage(
                relPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Private/",
                bucket = "Private",
                name = "IMG-20261208-WA0005.jpg",
            ),
        )
    }

    @Test
    fun screenshotsAndCameraPhotosKeepTheirOwnKind() {
        assertEquals(
            ImageKind.SCREENSHOT,
            MediaStoreIngestor.classifyImage(
                relPath = "Pictures/Screenshots/",
                bucket = "Screenshots",
                name = "Screenshot_20261208.png",
            ),
        )
        assertEquals(
            ImageKind.PHOTO,
            MediaStoreIngestor.classifyImage(
                relPath = "DCIM/Camera/",
                bucket = "Camera",
                name = "IMG_20261208_102100.jpg",
            ),
        )
    }
}
