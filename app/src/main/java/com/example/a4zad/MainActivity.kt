package com.example.a4zad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.a4zad.data.loadAvatar
import com.example.a4zad.data.loadCommentsForPost
import com.example.a4zad.data.loadPosts
import com.example.a4zad.model.Comment
import com.example.a4zad.model.PostLoadState
import com.example.a4zad.model.SocialPost
import com.example.a4zad.ui.theme._4zadTheme
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            _4zadTheme {
                SocialFeedScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialFeedScreen() {
    val context = LocalContext.current
    // rememberCoroutineScope() для запуска задач из composable
    val scope = rememberCoroutineScope()

    // Список состояний для каждого поста
    var postStates by remember { mutableStateOf<List<PostLoadState>>(emptyList()) }
    var isInitialLoading by remember { mutableStateOf(true) }

    // Job для отмены всех текущих загрузок аватарок/комментариев
    var loadingJob by remember { mutableStateOf<Job?>(null) }

    // Функция запуска/перезапуска загрузки
    fun startLoading() {
        // Job.cancel() — отменяем все дочерние задачи при обновлении
        loadingJob?.cancel()

        loadingJob = scope.launch {
            // Сначала загружаем список постов
            val posts = try {
                loadPosts(context)
            } catch (e: Exception) {
                isInitialLoading = false
                return@launch
            }

            // Инициализируем все посты в состоянии Loading сразу
            postStates = posts.map { PostLoadState.Loading }
            isInitialLoading = false

            // Для каждого поста параллельно запускаем загрузку аватарки и комментариев
            // Используем supervisorScope, чтобы ошибка одного поста не отменяла остальные
            supervisorScope {
                posts.mapIndexed { index, post ->
                    launch {
                        val state = loadPostData(context, post)
                        // Посты отображаются по мере готовности (не ждём всех сразу)
                        postStates = postStates.toMutableList().also { it[index] = state }
                    }
                }
            }
        }
    }

    // Запуск загрузки при первом открытии экрана
    LaunchedEffect(Unit) {
        startLoading()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Социальная лента", fontWeight = FontWeight.Bold) },
                actions = {
                    // Кнопка «Обновить» — отменяет все текущие загрузки и запускает заново
                    Button(
                        onClick = {
                            isInitialLoading = true
                            postStates = emptyList()
                            startLoading()
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("Обновить")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isInitialLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(postStates) { state ->
                        PostCard(state = state)
                    }
                }
            }
        }
    }
}

// Параллельная загрузка аватарки и комментариев для одного поста
// coroutineScope { } — для параллельной загрузки подзадач одного поста
suspend fun loadPostData(context: android.content.Context, post: SocialPost): PostLoadState {
    return try {
        supervisorScope {
            // async + await() для получения результатов параллельно
            val avatarDeferred = async {
                try {
                    loadAvatar(post.avatarUrl)
                } catch (e: Exception) {
                    null // если аватарка не загрузилась — null (покажем placeholder)
                }
            }
            val commentsDeferred = async {
                try {
                    loadCommentsForPost(context, post.id)
                } catch (e: Exception) {
                    emptyList<Comment>() // если комментарии не загрузились — пустой список
                }
            }

            // awaitAll() / await() — ждём оба результата
            val avatarUrl = avatarDeferred.await()
            val comments = commentsDeferred.await()

            PostLoadState.Ready(
                post = post,
                avatarUrl = avatarUrl,
                comments = comments
            )
        }
    } catch (e: Exception) {
        PostLoadState.Error(post = post, message = e.message ?: "Неизвестная ошибка")
    }
}

@Composable
fun PostCard(state: PostLoadState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        when (state) {
            is PostLoadState.Loading -> {
                // Состояние Loading
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Загрузка...", color = Color.Gray)
                    }
                }
            }

            is PostLoadState.Ready -> {
                // Состояние Ready — полная карточка поста
                Column(modifier = Modifier.padding(12.dp)) {
                    // Шапка: аватарка + имя автора
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Аватарка
                        if (state.avatarUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(state.avatarUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Аватарка",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            // Placeholder если аватарка не загрузилась
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFBDBDBD)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("?", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Пользователь ${state.post.userId}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Пост #${state.post.id}",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Заголовок и тело поста
                    Text(
                        text = state.post.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.post.body,
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )

                    // Комментарии
                    if (state.comments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Комментарии (${state.comments.size}):",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                        state.comments.forEach { comment ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Row {
                                Text(
                                    text = "${comment.name}: ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = comment.body,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Нет комментариев",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                    }
                }
            }

            is PostLoadState.Error -> {
                // Состояние Error
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = state.post.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚠️ ", fontSize = 16.sp)
                        Text(
                            text = "Ошибка: ${state.message}",
                            color = Color.Red,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}