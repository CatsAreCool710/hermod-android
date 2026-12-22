// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.ui.kit.KeepOffScreenshots
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ContentCopy
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.ui.kit.InfoDialog
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.copyText

/**
 * Opens the camera to scan a QR code, as ZXing's scanner does it; [onResult] gets its text. The
 * text is never logged: a login link in it logs in.
 */
@Composable
fun rememberQrScanner(onResult: (String) -> Unit): () -> Unit {
    val prompt = stringResource(R.string.qr_scan_prompt)
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.takeIf { it.isNotBlank() }?.let(onResult)
    }
    return {
        launcher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt(prompt)
                .setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }
}

/** [text] as a QR code, said as [description]. Black on white, as scanners read best. */
@Composable
fun QrCode(text: String, description: String, modifier: Modifier = Modifier) {
    val bitmap = remember(text) { runCatching { BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, 600, 600) }.getOrNull() }
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(),
            contentDescription = description,
            modifier = modifier.size(240.dp).background(Color.White).padding(8.dp),
        )
    }
}

/**
 * A link to give someone: as a QR code to scan, as text, and with buttons to copy and share it.
 * [secret] links (a login, an invitation) are copied as sensitive, kept out of clipboard previews.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkDialog(
    title: String,
    about: String,
    link: String,
    secret: Boolean,
    onDismiss: () -> Unit,
    /** Whether Share is offered: for links meant to be given, never for a login. */
    shareable: Boolean = !secret,
    appLink: String? = null,
) {
    val ctx = LocalContext.current
    // A secret link stays out of screenshots and the Recents preview while shown.
    if (secret) KeepOffScreenshots()
    InfoDialog(title = title, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(about)
            if (appLink != null) Text(stringResource(R.string.link_web_risk))
            QrCode(link, stringResource(R.string.qr_code_of, title))
            Text(link, style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KitButton(icon = Icons.Filled.ContentCopy, label = stringResource(if (appLink != null) R.string.link_copy_web else R.string.link_copy), onClick = { copyText(ctx, link, title, sensitive = secret) })
                if (appLink != null) {
                    KitButton(icon = Icons.Filled.ContentCopy, label = stringResource(R.string.link_copy_app), onClick = { copyText(ctx, appLink, title, sensitive = true) })
                }
                if (shareable) {
                    KitButton(icon = Icons.Filled.Share, label = stringResource(R.string.link_share), onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                        runCatching { ctx.startActivity(Intent.createChooser(send, title)) }
                    })
                }
            }
        }
    }
}
