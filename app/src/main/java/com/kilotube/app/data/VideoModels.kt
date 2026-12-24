package com.kilotube.app.data

data class VideoCardItem(
    val url: String,
    val title: String,
    val uploaderName: String,
    val uploaderAvatarUrl: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val uploadDate: String?,
    val isLive: Boolean = false
)

data class VideoStreamOption(
    val label: String,
    val height: Int,
    val fps: Int,
    val videoUrl: String,
    val audioUrl: String?, // null if muxed
    val isMuxed: Boolean
)

data class VideoDetail(
    val url: String,
    val title: String,
    val uploaderName: String,
    val uploaderAvatarUrl: String?,
    val subscriberCount: Long,
    val viewCount: Long,
    val likeCount: Long,
    val uploadDate: String?,
    val description: String,
    val durationSeconds: Long,
    val isLive: Boolean,
    val hlsUrl: String?,
    val dashMpdUrl: String?,
    val streamOptions: List<VideoStreamOption>,
    val relatedVideos: List<VideoCardItem>
)
