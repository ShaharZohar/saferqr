package com.saferqr.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saferqr.app.domain.model.InspectionResult
import com.saferqr.app.domain.model.ParsedPayload
import com.saferqr.app.domain.model.PayloadCategory
import com.saferqr.app.domain.model.RiskLevel
import com.saferqr.app.domain.model.SecurityFinding
import com.saferqr.app.domain.model.UnrollResult
import com.saferqr.app.domain.model.UnrollStatus
import com.saferqr.app.ui.theme.CautionAmber
import com.saferqr.app.ui.theme.DangerRed
import com.saferqr.app.ui.theme.SafeGreen
import com.saferqr.app.ui.theme.TrackerPurple

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PayloadInspectorSheet(
    inspection: InspectionResult,
    savedTitle: String,
    savedNotes: String,
    isUnrolling: Boolean,
    onUnrollUrl: () -> Unit,
    onUpdateMetadata: (title: String, category: PayloadCategory, notes: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var showRawPayload by remember { mutableStateOf(true) }
    var showEditDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header row: Format + Category + Edit Entry Label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgePill(
                        text = inspection.format.label,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    BadgePill(
                        text = inspection.suggestedCategory.label,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                TextButton(onClick = { showEditDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit entry label",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Label")
                }
            }

            // Title & optional user note
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = savedTitle.ifBlank { inspection.parsed.displayTitle },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (savedNotes.isNotBlank()) {
                    Text(
                        text = savedNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Security Risk Banner
            RiskBanner(
                riskLevel = inspection.security.riskLevel,
                summary = inspection.security.summary,
            )

            // Security Findings (if any)
            if (inspection.security.findings.isNotEmpty()) {
                SectionCard(title = "Security Findings") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        inspection.security.findings.forEach { finding ->
                            FindingRow(finding)
                        }
                    }
                }
            }

            // Type-specific Inspector Details & Safe Actions
            when (val parsed = inspection.parsed) {
                is ParsedPayload.UrlPayload -> UrlInspectorSection(
                    url = parsed,
                    unrollResult = inspection.unrollResult,
                    isUnrolling = isUnrolling,
                    riskLevel = inspection.security.riskLevel,
                    onUnroll = onUnrollUrl,
                    context = context,
                )
                is ParsedPayload.WifiPayload -> WifiInspectorSection(
                    wifi = parsed,
                    context = context,
                )
                is ParsedPayload.VCardPayload -> VCardInspectorSection(
                    vcard = parsed,
                    context = context,
                )
                is ParsedPayload.ProductPayload -> ProductInspectorSection(
                    product = parsed,
                    context = context,
                )
                is ParsedPayload.EmailPayload -> GenericFieldsSection(
                    title = "Email Draft",
                    fields = listOfNotNull(
                        "To" to parsed.address,
                        parsed.subject?.let { "Subject" to it },
                        parsed.body?.let { "Body" to it },
                    ),
                    primaryActionLabel = "Open Mail App",
                    onPrimaryAction = {
                        launchSafeIntent(
                            context,
                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${parsed.address}")).apply {
                                parsed.subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                                parsed.body?.let { putExtra(Intent.EXTRA_TEXT, it) }
                            },
                        )
                    },
                    copyValue = parsed.address,
                    context = context,
                )
                is ParsedPayload.PhonePayload -> GenericFieldsSection(
                    title = "Phone Number",
                    fields = listOf("Number" to parsed.number),
                    primaryActionLabel = "Open Dialer",
                    onPrimaryAction = {
                        launchSafeIntent(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${parsed.number}")))
                    },
                    copyValue = parsed.number,
                    context = context,
                )
                is ParsedPayload.SmsPayload -> GenericFieldsSection(
                    title = "Pre-filled SMS",
                    fields = listOfNotNull(
                        "Recipient" to parsed.number,
                        parsed.message?.let { "Message" to it },
                    ),
                    primaryActionLabel = "Open Messages",
                    onPrimaryAction = {
                        launchSafeIntent(
                            context,
                            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${parsed.number}")).apply {
                                parsed.message?.let { putExtra("sms_body", it) }
                            },
                        )
                    },
                    copyValue = parsed.number,
                    context = context,
                )
                is ParsedPayload.GeoPayload -> GenericFieldsSection(
                    title = "Geographic Coordinates",
                    fields = listOfNotNull(
                        "Latitude" to parsed.latitude.toString(),
                        "Longitude" to parsed.longitude.toString(),
                        parsed.query?.let { "Label" to it },
                    ),
                    primaryActionLabel = "Open in Maps",
                    onPrimaryAction = {
                        launchSafeIntent(
                            context,
                            Intent(Intent.ACTION_VIEW, Uri.parse("geo:${parsed.latitude},${parsed.longitude}")),
                        )
                    },
                    copyValue = "${parsed.latitude}, ${parsed.longitude}",
                    context = context,
                )
                is ParsedPayload.PlainTextPayload -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { copyToClipboard(context, "QR Text", parsed.text) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Text")
                        }
                    }
                }
            }

            // Always-accessible Exact Raw Payload block
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRawPayload = !showRawPayload },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Exact Raw Payload",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { copyToClipboard(context, "Raw QR Payload", inspection.rawPayload) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy raw payload",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Icon(
                                imageVector = if (showRawPayload) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                            )
                        }
                    }
                    AnimatedVisibility(visible = showRawPayload) {
                        Text(
                            text = inspection.rawPayload,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(10.dp),
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditHistoryMetadataDialog(
            initialTitle = savedTitle.ifBlank { inspection.parsed.displayTitle },
            initialCategory = inspection.suggestedCategory,
            initialNotes = savedNotes,
            onSave = { title, category, notes ->
                onUpdateMetadata(title, category, notes)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false },
        )
    }
}

@Composable
private fun UrlInspectorSection(
    url: ParsedPayload.UrlPayload,
    unrollResult: UnrollResult?,
    isUnrolling: Boolean,
    riskLevel: RiskLevel,
    onUnroll: () -> Unit,
    context: Context,
) {
    // Domain & Path breakdown
    SectionCard(title = "URL Anatomy") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyValueLine("Protocol", url.scheme.uppercase())
            KeyValueLine("Host", url.host.ifBlank { "(none)" })
            if (url.path.isNotBlank() && url.path != "/") {
                KeyValueLine("Path", url.path)
            }
            if (!url.userInfo.isNullOrBlank()) {
                KeyValueLine("User Info", url.userInfo)
            }
            if (!url.fragment.isNullOrBlank()) {
                KeyValueLine("Fragment", "#${url.fragment}")
            }
        }
    }

    // Query parameters & trackers
    if (url.queryParams.isNotEmpty()) {
        SectionCard(title = "Hidden / Query Parameters (${url.queryParams.size})") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                url.queryParams.forEach { param ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = param.key,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                color = if (param.isTracking) TrackerPurple else MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = param.value.ifBlank { "(empty)" },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (param.isTracking) {
                            BadgePill(text = "TRACKER", color = TrackerPurple)
                        }
                    }
                }
            }
        }
    }

    // Redirect & Domain Check
    if (url.isHttpWebUrl) {
        SectionCard(title = "Redirect & Domain Check") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    isUnrolling -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Unrolling redirects safely in the background...",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    unrollResult != null -> {
                        UnrollChainView(unrollResult)
                    }
                    else -> {
                        Text(
                            text = if (url.isShortener) {
                                "This is a shortened link. Unroll it to reveal the final destination before opening."
                            } else {
                                "Check whether this URL redirects to another domain in the background."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!isUnrolling) {
                    OutlinedButton(
                        onClick = onUnroll,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (unrollResult == null) "Unroll & Verify Destination" else "Re-check Redirects")
                    }
                }
            }
        }
    }

    // Explicit Open Actions
    val targetUrl = unrollResult?.finalUrl?.takeIf {
        unrollResult.status == UnrollStatus.SUCCESS || unrollResult.status == UnrollStatus.NO_REDIRECT
    } ?: url.rawUrl
    val hasTrackers = url.queryParams.any { it.isTracking }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (url.isHttpWebUrl) {
            Button(
                onClick = { openBrowserUrl(context, targetUrl) },
                modifier = Modifier.fillMaxWidth(),
                colors = if (riskLevel == RiskLevel.DANGEROUS) {
                    ButtonDefaults.buttonColors(containerColor = DangerRed)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (riskLevel == RiskLevel.DANGEROUS) {
                        "Open Anyway (High Risk)"
                    } else if (unrollResult != null && unrollResult.finalHost.isNotBlank()) {
                        "Open ${unrollResult.finalHost}"
                    } else {
                        "Open Link in Browser"
                    },
                )
            }

            if (hasTrackers && unrollResult == null) {
                OutlinedButton(
                    onClick = { openBrowserUrl(context, url.cleanUrl) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Without Trackers")
                }
            }
        }

        OutlinedButton(
            onClick = { copyToClipboard(context, "URL", targetUrl) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy Final URL")
        }
    }
}

@Composable
private fun UnrollChainView(result: UnrollResult) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (result.errorMessage != null) {
            Text(
                text = result.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (result.status == UnrollStatus.BLOCKED_PRIVATE_ADDRESS) DangerRed else CautionAmber,
            )
        }
        result.hops.forEachIndexed { idx, hop ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (hop.isHttps) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = null,
                    tint = if (hop.isHttps) SafeGreen else CautionAmber,
                    modifier = Modifier.size(14.dp),
                )
                BadgePill(
                    text = "${hop.statusCode}",
                    color = if (hop.statusCode in 300..399) CautionAmber else SafeGreen,
                )
                Text(
                    text = hop.url,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (idx < result.hops.lastIndex) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(14.dp),
                )
            }
        }
        if (result.finalUrl.isNotBlank()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            KeyValueLine("Final Destination", result.finalHost.ifBlank { result.finalUrl })
        }
    }
}

@Composable
private fun WifiInspectorSection(
    wifi: ParsedPayload.WifiPayload,
    context: Context,
) {
    var revealPassword by remember { mutableStateOf(false) }

    SectionCard(title = "Wi-Fi Credentials (Not Joined Automatically)") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyValueLine("Network (SSID)", wifi.ssid.ifBlank { "(empty)" })
            KeyValueLine("Security", wifi.securityType)
            KeyValueLine("Hidden Network", if (wifi.isHidden) "Yes" else "No")
            if (wifi.password.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Password",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (revealPassword) wifi.password else "•".repeat(wifi.password.length.coerceAtMost(16)),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                    IconButton(onClick = { revealPassword = !revealPassword }) {
                        Icon(
                            imageVector = if (revealPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle password visibility",
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (wifi.password.isNotBlank()) {
            Button(
                onClick = { copyToClipboard(context, "Wi-Fi Password", wifi.password) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Password")
            }
        }
        OutlinedButton(
            onClick = {
                launchSafeIntent(context, Intent(Settings.ACTION_WIFI_SETTINGS))
            },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Wi-Fi Settings")
        }
    }
}

@Composable
private fun VCardInspectorSection(
    vcard: ParsedPayload.VCardPayload,
    context: Context,
) {
    SectionCard(title = "Contact Fields") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (vcard.fullName.isNotBlank()) KeyValueLine("Name", vcard.fullName)
            vcard.organization?.let { KeyValueLine("Organization", it) }
            vcard.title?.let { KeyValueLine("Title", it) }
            vcard.phones.forEach { KeyValueLine("Phone", it) }
            vcard.emails.forEach { KeyValueLine("Email", it) }
            vcard.addresses.forEach { KeyValueLine("Address", it) }
            vcard.urls.forEach { KeyValueLine("Website", it) }
            vcard.note?.let { KeyValueLine("Note", it) }
        }
    }

    Button(
        onClick = {
            val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                type = ContactsContract.RawContacts.CONTENT_TYPE
                if (vcard.fullName.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.NAME, vcard.fullName)
                }
                vcard.organization?.let { putExtra(ContactsContract.Intents.Insert.COMPANY, it) }
                vcard.title?.let { putExtra(ContactsContract.Intents.Insert.JOB_TITLE, it) }
                vcard.phones.firstOrNull()?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
                vcard.emails.firstOrNull()?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
                vcard.note?.let { putExtra(ContactsContract.Intents.Insert.NOTES, it) }
            }
            launchSafeIntent(context, intent)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add to Contacts")
    }
}

@Composable
private fun ProductInspectorSection(
    product: ParsedPayload.ProductPayload,
    context: Context,
) {
    SectionCard(title = "Barcode Details") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyValueLine("Code", product.code)
            KeyValueLine("Symbology", product.format.label)
            product.isValidCheckDigit?.let { valid ->
                KeyValueLine("GS1 Check Digit", if (valid) "Valid" else "Invalid")
            }
            product.countryHint?.let { KeyValueLine("GS1 Prefix Region", it) }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = { copyToClipboard(context, "Barcode", product.code) },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy Code")
        }
        OutlinedButton(
            onClick = {
                val query = Uri.encode(product.code)
                openBrowserUrl(context, "https://www.google.com/search?q=$query")
            },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Lookup")
        }
    }
}

@Composable
private fun GenericFieldsSection(
    title: String,
    fields: List<Pair<String, String>>,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    copyValue: String,
    context: Context,
) {
    SectionCard(title = title) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fields.forEach { (k, v) -> KeyValueLine(k, v) }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(onClick = onPrimaryAction, modifier = Modifier.weight(1f)) {
            Text(primaryActionLabel)
        }
        OutlinedButton(
            onClick = { copyToClipboard(context, title, copyValue) },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy")
        }
    }
}

@Composable
private fun RiskBanner(riskLevel: RiskLevel, summary: String) {
    val (color, icon) = when (riskLevel) {
        RiskLevel.SAFE -> SafeGreen to Icons.Default.CheckCircle
        RiskLevel.CAUTION -> CautionAmber to Icons.Default.Warning
        RiskLevel.DANGEROUS -> DangerRed to Icons.Default.Error
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
        Column {
            Text(
                text = riskLevel.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun FindingRow(finding: SecurityFinding) {
    val dotColor = when (finding.severity) {
        RiskLevel.SAFE -> SafeGreen
        RiskLevel.CAUTION -> CautionAmber
        RiskLevel.DANGEROUS -> DangerRed
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column {
            Text(
                text = finding.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = finding.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun KeyValueLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun BadgePill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditHistoryMetadataDialog(
    initialTitle: String,
    initialCategory: PayloadCategory,
    initialNotes: String,
    onSave: (String, PayloadCategory, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var category by remember { mutableStateOf(initialCategory) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Label Scan Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g., Lobby Wi-Fi, Sushi Menu)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PayloadCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, category, notes) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

private fun openBrowserUrl(context: Context, url: String) {
    val normalized = if (!url.contains("://")) "https://$url" else url
    launchSafeIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
}

private fun launchSafeIntent(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "No app available to handle this action", Toast.LENGTH_SHORT).show()
        }
}
