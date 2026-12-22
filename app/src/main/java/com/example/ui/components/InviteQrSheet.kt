package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HomeTofySection
import com.example.ui.qr.QrInviteGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class QrDestination {
    INVITE,
    HOME,
    LIVE,
    WATCH,
    SOCIAL,
    CURRENT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteQrSheet(
    currentPageUrl: String,
    inviteUsername: String,
    suggestedUsername: String = "",
    onInviteUsernameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onCopyLink: (String) -> Unit,
    onShareLink: (String) -> Unit,
    onShareQrImage: (String) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = MaterialTheme.colorScheme.primary
    val accentArgb = accent.toArgb()

    var usernameInput by remember { mutableStateOf(inviteUsername) }
    var userEdited by remember { mutableStateOf(false) }
    var selectedDestination by remember { mutableStateOf(QrDestination.INVITE) }

    LaunchedEffect(inviteUsername) {
        if (!userEdited && inviteUsername.isNotEmpty() && usernameInput != inviteUsername) {
            usernameInput = inviteUsername
        }
    }

    val isCustomCurrentPage = remember(currentPageUrl) {
        val norm = currentPageUrl.trimEnd('/')
        HomeTofySection.isHomeTofyHost(currentPageUrl) &&
            HomeTofySection.entries.none { it.baseUrl.trimEnd('/') == norm } &&
            !norm.contains("/invite/", ignoreCase = true)
    }

    val sanitizedUser = remember(usernameInput) {
        HomeTofySection.sanitizeInviteUsername(usernameInput)
    }
    val inviteUrl = remember(sanitizedUser) {
        HomeTofySection.buildInviteUrl(sanitizedUser)
    }

    val selectedUrl = when (selectedDestination) {
        QrDestination.INVITE -> inviteUrl
        QrDestination.HOME -> HomeTofySection.HOME.baseUrl
        QrDestination.LIVE -> HomeTofySection.LIVE.baseUrl
        QrDestination.WATCH -> HomeTofySection.WATCH.baseUrl
        QrDestination.SOCIAL -> HomeTofySection.SOCIAL.baseUrl
        QrDestination.CURRENT -> if (isCustomCurrentPage) currentPageUrl else inviteUrl
    }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(true) }

    LaunchedEffect(selectedUrl, accentArgb) {
        isGenerating = true
        val generated = withContext(Dispatchers.Default) {
            QrInviteGenerator.generateQrBitmap(
                context = context,
                content = selectedUrl,
                sizePx = 720,
                accentColorArgb = accentArgb,
            )
        }
        qrBitmap = generated
        isGenerating = false
    }

    val displayPath = remember(selectedUrl) {
        HomeTofySection.formatDisplayPath(selectedUrl)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("invite_qr_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.qr_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("invite_qr_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(id = R.string.cd_close),
                    )
                }
            }

            Text(
                text = stringResource(id = R.string.qr_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
            )

            // Destination selector chips (Invitación personal first!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedDestination == QrDestination.INVITE,
                    onClick = { selectedDestination = QrDestination.INVITE },
                    label = { Text(stringResource(id = R.string.qr_chip_invite)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.2f),
                        selectedLabelColor = accent,
                    ),
                    modifier = Modifier.testTag("qr_chip_invite"),
                )
                if (isCustomCurrentPage) {
                    FilterChip(
                        selected = selectedDestination == QrDestination.CURRENT,
                        onClick = { selectedDestination = QrDestination.CURRENT },
                        label = { Text(stringResource(id = R.string.qr_chip_current)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent,
                        ),
                        modifier = Modifier.testTag("qr_chip_current"),
                    )
                }
                listOf(
                    QrDestination.HOME to HomeTofySection.HOME,
                    QrDestination.LIVE to HomeTofySection.LIVE,
                    QrDestination.WATCH to HomeTofySection.WATCH,
                    QrDestination.SOCIAL to HomeTofySection.SOCIAL,
                ).forEach { (dest, section) ->
                    FilterChip(
                        selected = selectedDestination == dest,
                        onClick = { selectedDestination = dest },
                        label = { Text(stringResource(id = section.labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent,
                        ),
                        modifier = Modifier.testTag("qr_chip_${section.id}"),
                    )
                }
            }

            if (selectedDestination == QrDestination.INVITE) {
                if (sanitizedUser.isEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = accent.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(id = R.string.qr_username_required_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { raw ->
                        userEdited = true
                        val noControl = raw.replace(Regex("""[\r\n\t]"""), "").take(80)
                        usernameInput = noControl
                        onInviteUsernameChange(HomeTofySection.sanitizeInviteUsername(noControl))
                    },
                    label = { Text(stringResource(id = R.string.qr_username_label)) },
                    placeholder = { Text(stringResource(id = R.string.qr_username_placeholder)) },
                    prefix = {
                        Text(
                            text = stringResource(id = R.string.qr_username_prefix),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (usernameInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    userEdited = true
                                    usernameInput = ""
                                    onInviteUsernameChange("")
                                },
                                modifier = Modifier.testTag("clear_invite_username_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(id = R.string.cd_clear_username),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    supportingText = {
                        Text(stringResource(id = R.string.qr_username_helper))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_username_input"),
                )
                if (suggestedUsername.isNotBlank() && sanitizedUser != suggestedUsername) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AssistChip(
                            onClick = {
                                userEdited = true
                                usernameInput = suggestedUsername
                                onInviteUsernameChange(suggestedUsername)
                            },
                            label = {
                                Text(
                                    text = stringResource(
                                        id = R.string.qr_username_suggestion_chip,
                                        suggestedUsername,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = accent.copy(alpha = 0.12f),
                                labelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.testTag("qr_username_suggestion_chip"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Branded QR Invite Card preview
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(24.dp),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hometofy_favicon),
                            contentDescription = stringResource(id = R.string.cd_brand_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = stringResource(id = R.string.qr_card_cta),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .size(236.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = qrBitmap
                        when {
                            isGenerating && bmp == null -> {
                                CircularProgressIndicator(
                                    color = accent,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            bmp != null -> {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = stringResource(
                                        id = R.string.cd_qr_code,
                                        displayPath,
                                    ),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(216.dp)
                                        .testTag("qr_code_image"),
                                )
                            }
                            else -> {
                                Text(
                                    text = stringResource(id = R.string.qr_error_generating),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF111318),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = displayPath,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("qr_display_url"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { onShareQrImage(selectedUrl) },
                enabled = qrBitmap != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_qr_image_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.qr_action_share_image),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onCopyLink(selectedUrl) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("qr_copy_link_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.qr_action_copy),
                        maxLines = 1,
                    )
                }

                OutlinedButton(
                    onClick = { onShareLink(selectedUrl) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("qr_share_link_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.qr_action_share_link),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
