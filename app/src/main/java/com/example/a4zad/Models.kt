package com.example.a4zad.model

import kotlinx.serialization.Serializable

@Serializable
data class SocialPost(
    val id: Int,
    val userId: Int,
    val title: String,
    val body: String,
    val avatarUrl: String
)

@Serializable
data class Comment(
    val postId: Int,
    val id: Int,
    val name: String,
    val body: String
)

// Состояние загрузки одного поста: Loading / Ready / Error
sealed class PostLoadState {
    object Loading : PostLoadState()
    data class Ready(
        val post: SocialPost,
        val avatarUrl: String?,       // null — если аватарка не загрузилась
        val comments: List<Comment>   // пусто — если комментарии не загрузились
    ) : PostLoadState()
    data class Error(
        val post: SocialPost,
        val message: String
    ) : PostLoadState()
}