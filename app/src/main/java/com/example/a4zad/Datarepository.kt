// Файл: app/src/main/java/com/example/a4zad/data/DataRepository.kt

package com.example.a4zad.data

import android.content.Context
import com.example.a4zad.model.Comment
import com.example.a4zad.model.SocialPost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

// Загрузка всех постов из assets/social_posts.json
// withContext(Dispatchers.IO) — чтение файла вне главного потока
suspend fun loadPosts(context: Context): List<SocialPost> = withContext(Dispatchers.IO) {
    delay(300) // имитация задержки
    val raw = context.assets.open("social_posts.json").bufferedReader().use { it.readText() }
    json.decodeFromString<List<SocialPost>>(raw)
}

// Загрузка комментариев из assets/comments.json с фильтрацией по postId
// withContext(Dispatchers.IO) + delay() — имитация сетевого запроса
suspend fun loadCommentsForPost(context: Context, postId: Int): List<Comment> =
    withContext(Dispatchers.IO) {
        delay((500..1200).random().toLong()) // разное время ответа для каждого поста
        val raw = context.assets.open("comments.json").bufferedReader().use { it.readText() }
        val allComments = json.decodeFromString<List<Comment>>(raw)
        // try-catch внутри async — случайный сбой (10% шанс) для демонстрации ошибки
        if ((0..9).random() == 0) throw RuntimeException("Ошибка загрузки комментариев")
        allComments.filter { it.postId == postId }
    }

// Имитация загрузки аватарки — возвращает url или выбрасывает исключение
suspend fun loadAvatar(avatarUrl: String): String = withContext(Dispatchers.IO) {
    delay((400..900).random().toLong()) // имитация сетевой задержки
    // try-catch внутри async — случайный сбой (10% шанс) для демонстрации ошибки
    if ((0..9).random() == 0) throw RuntimeException("Ошибка загрузки аватарки")
    avatarUrl
}