package com.punith.awkwardfree.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.punith.awkwardfree.model.upiReceiveQr
import com.punith.awkwardfree.util.reportFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class QrPreview(
    val loading: Boolean,
    val image: ImageBitmap? = null,
)

@Composable
internal fun UpiQrDialog(
    upi: String,
    name: String,
    onDismiss: () -> Unit,
) {
    val previewState = remember(upi, name) { mutableStateOf(QrPreview(loading = true)) }
    LaunchedEffect(upi, name) {
        val image = withContext(Dispatchers.Default) { renderQr(upi, name) }
        previewState.value = QrPreview(loading = false, image = image)
    }
    val preview = previewState.value
    val image = preview.image
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your UPI QR") },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    preview.loading -> CircularProgressIndicator()
                    image != null ->
                        Image(
                            bitmap = image,
                            contentDescription = "UPI QR code for $upi",
                            modifier = Modifier.size(240.dp).background(Color.White),
                            filterQuality = FilterQuality.None,
                        )
                    else -> Text("Couldn’t create the QR. Check your saved name and UPI ID.")
                }
                Text(name, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                Text(upi, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "The payer chooses the amount in their UPI app. Confirm the payment before marking a tab settled.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun renderQr(
    upi: String,
    name: String,
): ImageBitmap? =
    try {
        val matrix = upiReceiveQr(upi, name)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) {
                android.graphics.Color.BLACK
            } else {
                android.graphics.Color.WHITE
            }
        }
        Bitmap
            .createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            .apply {
                setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            }.asImageBitmap()
    } catch (failure: Exception) {
        reportFailure("Generate UPI QR", failure)
        null
    }
