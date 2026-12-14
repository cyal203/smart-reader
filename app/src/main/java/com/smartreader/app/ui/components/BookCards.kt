package com.smartreader.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.smartreader.app.data.db.BookEntity
import com.smartreader.app.domain.format.Format
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.absoluteValue

/** Capa do livro: imagem extraída ou placeholder com gradiente determinístico. */
@Composable
fun BookCover(
    book: BookEntity,
    coverFile: File?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    if (coverFile != null && coverFile.exists()) {
        AsyncImage(
            model = coverFile,
            contentDescription = book.title,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
        )
    } else {
        val palette = coverPalette(book.title)
        Box(
            modifier = modifier
                .clip(shape)
                .background(Brush.linearGradient(palette))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (book.format == Format.PDF.name) Icons.Filled.PictureAsPdf
                    else Icons.Filled.Book,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = book.title.take(2).uppercase(Locale.ROOT),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
        }
    }
}

private fun coverPalette(seed: String): List<Color> {
    val hues = listOf(
        Color(0xFF1B3A5C) to Color(0xFF4FA3E3),
        Color(0xFF5C1B3A) to Color(0xFFE34FA3),
        Color(0xFF1B5C2F) to Color(0xFF4FE37A),
        Color(0xFF5C4A1B) to Color(0xFFE3C44F),
        Color(0xFF3A1B5C) to Color(0xFF9B4FE3),
        Color(0xFF5C331B) to Color(0xFFE38B4F),
    )
    val idx = (seed.hashCode().absoluteValue) % hues.size
    return listOf(hues[idx].first, hues[idx].second)
}

/** Formatação compacta de data. */
fun formatDate(millis: Long?): String =
    if (millis == null) "—"
    else SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))

/** Cartão de livro em grade. */
@Composable
fun BookGridCard(
    book: BookEntity,
    coverFile: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = onClick,
    ) {
        Column {
            Box {
                BookCover(
                    book = book,
                    coverFile = coverFile,
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.72f),
                )
                if (book.favorite) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Favorito",
                        tint = Color(0xFFE5484D),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author ?: "Autor desconhecido",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.progress in 0.01f..0.999f) {
                    LinearProgressIndicator(
                        progress = { book.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp),
                    )
                } else if (book.status == 2) {
                    Text(
                        text = "Concluído",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** Linha de livro em lista. */
@Composable
fun BookListRow(
    book: BookEntity,
    coverFile: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(
                book = book,
                coverFile = coverFile,
                modifier = Modifier.size(width = 44.dp, height = 60.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(book.author ?: "Autor desconhecido")
                        append(" • ")
                        append(book.format)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.progress > 0f && book.status != 2) {
                    LinearProgressIndicator(
                        progress = { book.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp),
                    )
                }
            }
            if (book.favorite) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "Favorito",
                    tint = Color(0xFFE5484D),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
