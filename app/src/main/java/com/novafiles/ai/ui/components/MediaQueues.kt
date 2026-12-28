package com.novafiles.ai.ui.components

import com.novafiles.ai.data.FileItem

/**
 * In-memory queue holder to avoid Android Intent TransactionTooLargeException
 * when opening folders with hundreds of images or videos.
 */
object MediaQueues {
    var pendingImages: List<FileItem> = emptyList()
    var pendingVideos: List<FileItem> = emptyList()
    var pendingAudios: List<FileItem> = emptyList()
}
