package cz.euroklicmapa.ui.screens

import cz.euroklicmapa.util.t
import cz.euroklicmapa.ui.components.JourneySheet
import cz.euroklicmapa.ui.theme.VariantStatusBar
import cz.euroklicmapa.ui.theme.PhotoCaptionScrim
import cz.euroklicmapa.ui.theme.PhotoCaptionText

import cz.euroklicmapa.ui.theme.contrastBorder
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import cz.euroklicmapa.EuroklicApplication
import cz.euroklicmapa.R
import cz.euroklicmapa.data.auth.AuthState
import cz.euroklicmapa.data.local.PickupPointEntity
import cz.euroklicmapa.data.local.WcLocationEntity
import cz.euroklicmapa.data.model.WcComment
import cz.euroklicmapa.ui.map.MiniMap
import cz.euroklicmapa.ui.components.LoginDialog
import cz.euroklicmapa.ui.components.SourceBadge
import cz.euroklicmapa.ui.theme.originalSourceLabel
import cz.euroklicmapa.ui.components.SourceGlyph
import cz.euroklicmapa.ui.components.StatusBadge
import cz.euroklicmapa.ui.components.rememberImagePicker
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.ui.viewmodel.DetailState
import cz.euroklicmapa.ui.viewmodel.DetailViewModel
import cz.euroklicmapa.ui.viewmodel.DetailViewModelFactory
import cz.euroklicmapa.util.OpenState
import cz.euroklicmapa.util.accessAidLabel
import cz.euroklicmapa.util.isAccessAid
import cz.euroklicmapa.util.PlaceStatus
import cz.euroklicmapa.util.countryName
import cz.euroklicmapa.util.distanceBetween
import cz.euroklicmapa.util.isForeignCountry
import cz.euroklicmapa.util.isStaleVerification
import cz.euroklicmapa.util.formatDistance
import cz.euroklicmapa.util.formatWalkingTime
import cz.euroklicmapa.util.launchNavigation
import cz.euroklicmapa.util.MAX_WALK_MINUTES
import cz.euroklicmapa.util.NavMode
import cz.euroklicmapa.util.walkingMinutes
import cz.euroklicmapa.util.openUrl
import cz.euroklicmapa.util.parseOpeningHours
import cz.euroklicmapa.util.sanitizeStationHours
import cz.euroklicmapa.util.placeStatus
import org.osmdroid.util.GeoPoint
import java.util.Calendar

private const val KEY_STATUS_URL = "https://euroklic.odjezdy.online/clanky/jak-vybavit-euroklic/"

/** OSM imports often dump `[Wheelchair: yes]` into `description`; make it readable. */
private fun prettifyDescription(raw: String): String {
    val m = Regex("""^\[?\s*wheelchair\s*[:=]\s*(\w+)\s*]?$""", RegexOption.IGNORE_CASE)
        .find(raw.trim()) ?: return raw
    return when (m.groupValues[1].lowercase()) {
        "yes" -> t("Bezbariérový přístup: ano")
        "limited" -> t("Bezbariérový přístup: částečně")
        "no" -> t("Bezbariérový přístup: ne")
        else -> raw
    }
}

@Composable
fun DetailScreen(
    id: String,
    type: String,
    onBack: () -> Unit,
    viewModel: DetailViewModel = viewModel(
        factory = with(LocalContext.current.applicationContext as EuroklicApplication) {
            DetailViewModelFactory(
                repository, locationRepository, favoritesRepository, addPlaceRepository, votePrefs,
                id.toIntOrNull() ?: 0, type,
            )
        },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val askWhy by viewModel.askWhy.collectAsStateWithLifecycle()
    val voting by viewModel.voting.collectAsStateWithLifecycle()
    val myVote by viewModel.myVote.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val photoUploading by viewModel.photoUploading.collectAsStateWithLifecycle()
    val comments by viewModel.comments.collectAsStateWithLifecycle()
    val commentPosting by viewModel.commentPosting.collectAsStateWithLifecycle()
    val reportSending by viewModel.reportSending.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = context.applicationContext as EuroklicApplication
    val authState by app.authRepository.state.collectAsStateWithLifecycle()
    val loggedIn = authState is AuthState.LoggedIn
    var showLoginDialog by remember { mutableStateOf(false) }
    val imagePicker = rememberImagePicker { uri -> viewModel.uploadPhoto(uri) }

    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        // Also a Toast: the inline copy under the vote buttons is easy to miss (e.g. after a
        // comment submit the composer is scrolled into view and the vote row is off-screen).
        Toast.makeText(context, m, Toast.LENGTH_SHORT).show()
        kotlinx.coroutines.delay(3500)
        viewModel.consumeMessage()
    }

    val navTarget: GeoPoint? = when (val s = state) {
        is DetailState.WcDetail -> GeoPoint(s.wc.latitude, s.wc.longitude)
        is DetailState.PickupDetail -> GeoPoint(s.pp.latitude, s.pp.longitude)
        else -> null
    }
    val navLabel = when (val s = state) {
        is DetailState.WcDetail -> s.wc.name
        is DetailState.PickupDetail -> s.pp.orgName
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            when (val s = state) {
                is DetailState.Loading -> Box(
                    Modifier.fillMaxSize().padding(top = 120.dp),
                    contentAlignment = Alignment.TopCenter,
                ) { CircularProgressIndicator() }

                is DetailState.Error -> {
                    Hero(photoUrl = null, isPickup = type != "WC", name = null)
                    Text(
                        t("Toto místo se nepodařilo načíst."),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is DetailState.WcDetail -> WcBody(
                    wc = s.wc,
                    userLocation = userLocation,
                    voting = voting,
                    myVote = myVote,
                    message = message,
                    onVote = viewModel::vote,
                    showWhy = askWhy,
                    onWhyHandled = viewModel::onWhyHandled,
                    photoUploading = photoUploading,
                    comments = comments,
                    onAddPhoto = {
                        if (loggedIn) imagePicker.request() else showLoginDialog = true
                    },
                    loggedIn = loggedIn,
                    commentPosting = commentPosting,
                    onSubmitComment = viewModel::postComment,
                    onRequestLogin = { showLoginDialog = true },
                    reportSending = reportSending,
                    onReportProblem = viewModel::reportProblem,
                )
                is DetailState.PickupDetail -> PickupBody(s.pp, userLocation)
            }
            Spacer(Modifier.height(96.dp)) // room for the sticky bar
        }

        VariantStatusBar(EuroklicTheme.extended.hero)

        // Back button floating over the hero
        Surface(
            border = contrastBorder(),
            onClick = onBack,
            shape = EuroklicTheme.shapes.round,
            color = EuroklicTheme.extended.cardSurface,
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp)
                .size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Zpět"))
            }
        }

        if (state is DetailState.WcDetail || state is DetailState.PickupDetail) {
            // Share the recipient-usable web page (`/lokace/{id}-{slug}`), never the
            // `euroklicmapa://` deep link — that's useless to anyone without the app.
            val shareText = when (val s = state) {
                is DetailState.WcDetail ->
                    s.wc.webUrl?.takeIf { it.isNotBlank() }?.let { "${s.wc.name}\n$it" }
                        ?: "${s.wc.name}\nhttps://euroklic.odjezdy.online/"
                is DetailState.PickupDetail -> "${s.pp.orgName}\nhttps://euroklic.odjezdy.online/"
                else -> "https://euroklic.odjezdy.online/"
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    border = contrastBorder(),
                    onClick = {
                        try {
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, shareText)
                            context.startActivity(Intent.createChooser(send, null))
                        } catch (_: Exception) {
                            Toast.makeText(context, t("Nelze sdílet."), Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = EuroklicTheme.shapes.round,
                    color = EuroklicTheme.extended.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shadowElevation = 3.dp,
                    // 48dp touch target (an outer .size() clamps Surface's built-in
                    // minimumInteractiveComponentSize, so it has to be 48 here).
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Share, contentDescription = t("Sdílet místo"))
                    }
                }
                Surface(
                    border = contrastBorder(),
                    onClick = viewModel::toggleFavorite,
                    shape = EuroklicTheme.shapes.round,
                    color = EuroklicTheme.extended.cardSurface,
                    contentColor = if (isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isFavorite) t("Odebrat z oblíbených") else t("Přidat do oblíbených"),
                        )
                    }
                }
            }
        }

        if (navTarget != null) {
            // Walking only where it makes sense (≈45 min), otherwise public transport. The mode is passed
            // to the maps app, which draws the route; bounded by the straight line, so it is only a hint.
            val straight = userLocation?.let { distanceBetween(it, navTarget) }
            val walkingOk = straight != null && walkingMinutes(straight) <= MAX_WALK_MINUTES
            val modes = when {
                straight == null -> listOf(NavMode.WALKING)
                walkingOk -> listOf(NavMode.WALKING, NavMode.TRANSIT)
                else -> listOf(NavMode.TRANSIT)
            }
            var chosen by rememberSaveable { mutableStateOf(NavMode.WALKING) }
            var showJourney by rememberSaveable { mutableStateOf(false) }
            val mode = if (chosen in modes) chosen else modes.first()
            if (showJourney) {
                JourneySheet(
                    target = navTarget,
                    targetName = navLabel,
                    origin = userLocation,
                    onOpenMaps = { launchNavigation(context, navTarget.latitude, navTarget.longitude, navLabel, NavMode.TRANSIT) },
                    onDismiss = { showJourney = false },
                )
            }
            NavigateBar(
                modes = if (straight == null) emptyList() else modes,
                selected = mode,
                onSelect = { chosen = it },
                walkingMinutes = straight?.let { walkingMinutes(it) },
                tooFarKm = if (straight != null && !walkingOk) formatDistance(straight) else null,
                onClick = { m -> launchNavigation(context, navTarget.latitude, navTarget.longitude, navLabel, m) },
                onJourney = { showJourney = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showLoginDialog) {
        LoginDialog(
            onDismiss = { showLoginDialog = false },
            onContinue = { openUrl(context, app.authRepository.buildLoginUri().toString()) },
        )
    }
}

@Composable
private fun Hero(photoUrl: String?, isPickup: Boolean, name: String?, onPhotoClick: (() -> Unit)? = null, isAid: Boolean = false) {
    // Without a photo the band only has to hold the floating back / share buttons (12 + 48 + 12 dp).
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier = Modifier.fillMaxWidth().height(if (photoUrl.isNullOrBlank()) statusBar + 72.dp else 240.dp)) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = name?.let { "Fotografie: $it" },
                placeholder = painterResource(R.drawable.placeholder),
                error = painterResource(R.drawable.placeholder),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .let { m ->
                        if (onPhotoClick == null) {
                            m
                        } else {
                            m.clickable(onClickLabel = t("Otevřít na celou obrazovku"), onClick = onPhotoClick)
                                .semantics { role = Role.Button }
                        }
                    },
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(top = statusBar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPickup) Icons.Rounded.Directions else if (isAid) Icons.Rounded.Accessible else Icons.Rounded.Wc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        // top scrim so the white back button always has contrast
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent)),
                ),
        )
    }
}

/** Fullscreen photo viewer (pinch-zoom, double-tap) opened from [Hero]. Shows who submitted the
 *  photo when the backend sends it (`photo_author`) — absent on older/un-migrated rows. */
@Composable
private fun PhotoViewerDialog(url: String, author: String?, contentDescription: String?, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ZoomableImage(model = url, contentDescription = contentDescription)
            Surface(
                border = contrastBorder(),
                onClick = onDismiss,
                shape = EuroklicTheme.shapes.round,
                color = Color.Black.copy(alpha = 0.5f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = t("Zavřít"))
                }
            }
            if (!author.isNullOrBlank()) {
                Text(
                    "Foto: $author",
                    color = PhotoCaptionText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .clip(EuroklicTheme.shapes.pill)
                        .background(PhotoCaptionScrim)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Pinch-to-zoom (1x-5x) + pan; double-tap toggles between 1x and 2x. [model] is anything Coil
 *  accepts — a remote URL (photos) or a local file (floor plan SVG cache). */
@Composable
private fun ZoomableImage(model: Any?, contentDescription: String?) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = if (scale <= 1f) Offset.Zero else offset + panChange
    }
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = painterResource(R.drawable.placeholder),
        error = painterResource(R.drawable.placeholder),
        contentScale = ContentScale.Fit,
        // Gesture detection must read raw screen-pixel drags — attaching it below graphicsLayer
        // (inside the already-scaled coordinate space) divides every pan delta by the current
        // zoom, so panning felt like it only tracked ~15-50px of a full-length drag at high zoom.
        modifier = Modifier
            .fillMaxSize()
            .transformable(transformState)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2f
                        }
                    },
                )
            }
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
            ),
    )
}

@Composable
private fun WcBody(
    wc: WcLocationEntity,
    userLocation: GeoPoint?,
    voting: Boolean,
    myVote: Boolean?,
    message: String?,
    onVote: (Boolean) -> Unit,
    showWhy: Boolean,
    onWhyHandled: () -> Unit,
    photoUploading: Boolean,
    comments: List<WcComment>?,
    onAddPhoto: () -> Unit,
    loggedIn: Boolean,
    commentPosting: Boolean,
    onSubmitComment: (String) -> Unit,
    onRequestLogin: () -> Unit,
    reportSending: Boolean,
    onReportProblem: (cz.euroklicmapa.data.model.ReportReason, String?, (Boolean) -> Unit) -> Unit,
) {
    var showPhotoViewer by remember { mutableStateOf(false) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    val hasPhoto = !wc.photoUrl.isNullOrBlank()
    val isAid = isAccessAid(wc.amenity)
    Hero(
        photoUrl = wc.photoUrl,
        isPickup = false,
        name = wc.name,
        onPhotoClick = if (hasPhoto) ({ showPhotoViewer = true }) else null,
        isAid = isAccessAid(wc.amenity),
    )
    if (showPhotoViewer && hasPhoto) {
        PhotoViewerDialog(
            url = wc.photoUrl!!,
            author = wc.photoAuthor,
            contentDescription = "Fotografie: ${wc.name}",
            onDismiss = { showPhotoViewer = false },
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(wc.name, style = MaterialTheme.typography.headlineMedium, color = EuroklicTheme.extended.textStrong)
        if (isAccessAid(wc.amenity)) {
            Text(
                t("%s – není to toaleta. Místo je jen ze seznamu, jeho stav nikdo neověřil.", accessAidLabel(wc.amenity)),
                style = MaterialTheme.typography.bodyLarge,
                color = EuroklicTheme.extended.textStrong,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceBadge(source = wc.source, isPickup = false)
            StatusBadge(likes = wc.likes, dislikes = wc.dislikes, isCd = wc.source == "cd")
            if (isForeignCountry(wc.country)) ForeignBadge(wc.country)
        }

        cz.euroklicmapa.data.model.ReportReason.publicText(wc.activeReport)?.let { ActiveReportCard(it, wc.activeReportDate) }
        AccessCard(requiresKey = wc.access == "eurokey", wheelchair = wc.wheelchair, isAid = isAid)
        // NRZP and people write where exactly the place is; other sources only fill in boilerplate.
        val describesPlace = wc.source == "nrzp" || wc.source == "user"
        wc.description?.takeIf { describesPlace && it.isNotBlank() }?.let { Section(t("Kde to je"), it) }
        OpeningHoursSection(hall = wc.openingHours, wc = wc.wcOpeningHours, isAid = isAid)

        // The one thing this app asks of you: did it work? Big, plain buttons straight under
        // the facts; everything else is one tap away behind "Více informací".
        VoteRow(
            myVote = myVote,
            voting = voting,
            message = message,
            isAid = isAid,
            onVote = onVote,
        )
        if (showWhy) {
            WhyNotDialog(
                loggedIn = loggedIn,
                sending = reportSending,
                onPick = { reason -> onReportProblem(reason, null) { onWhyHandled() } },
                onLogin = { onWhyHandled(); onRequestLogin() },
                onDismiss = onWhyHandled,
            )
        }
        // A11 — you're literally standing at a place that's flagged as broken: nudge a re-check.
        val reported = remember(wc.source, wc.likes, wc.dislikes, wc.lastVerified) {
            placeStatus(wc.source, wc.likes, wc.dislikes, wc.lastVerified) == PlaceStatus.REPORTED
        }
        val atThisPlace = userLocation?.let {
            distanceBetween(GeoPoint(wc.latitude, wc.longitude), it) <= 75.0
        } ?: false
        if (reported && atThisPlace) {
            VerifyPresenceCard(voting = voting, onVote = onVote)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailActionButton(
                icon = Icons.Rounded.AddAPhoto,
                label = if (hasPhoto) t("Jiná fotka") else t("Přidat fotku"),
                loading = photoUploading,
                onClick = onAddPhoto,
                modifier = Modifier.weight(1f),
            )
            DetailActionButton(
                icon = Icons.Rounded.Info,
                label = if (showMore) t("Méně informací") else t("Více informací"),
                loading = false,
                onClick = { showMore = !showMore },
                modifier = Modifier.weight(1f),
            )
        }

        if (showMore) {
            DistanceCard(GeoPoint(wc.latitude, wc.longitude), userLocation)
            MiniMap(
                lat = wc.latitude,
                lon = wc.longitude,
                modifier = Modifier.fillMaxWidth().height(140.dp).clip(EuroklicTheme.shapes.card),
            )
            TransitStopsCard(wc.latitude, wc.longitude, wc.name)
            wc.description?.takeIf { it.isNotBlank() && !describesPlace }?.let {
                Section(t("Popis"), prettifyDescription(it))
            }
            wc.note?.takeIf { it.isNotBlank() }?.let { Section(t("Poznámka"), it) }
            wc.accessibilityNote?.takeIf { it.isNotBlank() }?.let { ExpandableSection(t("Přístupnost stanice"), it) }
            wc.floorPlanUrl?.takeIf { it.isNotBlank() }?.let { FloorPlanSection(wc.id, it) }
        // Provenance metadata is visually separated from the practical info above it.
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Section(t("Původní zdroj"), originalSourceLabel(wc.source))
        wc.lastVerified?.let {
            Section(t("Naposledy ověřeno"), it.substringBefore(" "))
            // STALE — the place once got confirmed but it's since aged out of "recently
            // verified"; say so explicitly instead of silently reading as never-checked.
            if (isStaleVerification(it)) {
                Text(
                    t("Ověření je starší — informace mohou být neaktuální."),
                    style = MaterialTheme.typography.bodySmall,
                    color = EuroklicTheme.extended.warning,
                )
            }
        }

        CommentsSection(
            comments = comments,
            loggedIn = loggedIn,
            posting = commentPosting,
            onSubmit = onSubmitComment,
            onRequestLogin = onRequestLogin,
        )

        ReportProblemRow(
            loggedIn = loggedIn,
            sending = reportSending,
            onSubmit = onReportProblem,
            onRequestLogin = onRequestLogin,
        )
        ReportLink(wc.webUrl)
        }
    }
}

/**
 * "Zastávky a odjezdy poblíž" — up to 3 nearest stops (public odjezdy.online JSON), tap opens the
 * odjezdy.online /blizko page. While loading or on any error/empty result the card is hidden
 * (offline-safe); the rest of the detail never depends on it.
 */
@Composable
private fun TransitStopsCard(lat: Double, lon: Double, name: String?) {
    val context = LocalContext.current
    val url = String.format(java.util.Locale.US, "https://app.odjezdy.online/blizko?lat=%.6f&lng=%.6f", lat, lon)
    val stops by produceState<List<cz.euroklicmapa.data.remote.NearbyStop>>(emptyList(), lat, lon) {
        value = cz.euroklicmapa.data.remote.NearbyStopsRepository().nearby(lat, lon)
    }
    if (stops.isEmpty()) return
    Surface(
        border = contrastBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t("Zastávky a odjezdy poblíž"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            stops.forEach { stop ->
                val stopUrl = "https://app.odjezdy.online/zastavka/" + android.net.Uri.encode(stop.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = t("Zobrazit odjezdy")) { openUrl(context, stopUrl) }
                        .semantics(mergeDescendants = true) {
                            contentDescription = t("%s, %s metrů. Zobrazit odjezdy v prohlížeči.", stop.name, stop.distanceM)
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stop.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatDistance(stop.distanceM.toDouble()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = t("Otevřít mapu zastávek")) { openUrl(context, url) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t("Všechny zastávky v okolí"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ForeignBadge(country: String?) {
    Text(
        countryName(country),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(EuroklicTheme.shapes.pill)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Merges the old separate KeyRequiredCard + WheelchairCard into one box — two stacked
 *  full-width cards for two one-line facts read as clutter; one card, two lines doesn't. */
/** Someone logged in reported this place in the last 30 days; the server hides it when resolved. */
@Composable
private fun ActiveReportCard(text: String, date: String?) {
    Surface(
        border = contrastBorder(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                t("Nahlášeno: %s", text),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                listOfNotNull(date?.let(::shortDate), t("od přihlášeného uživatele, neověřeno")).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/** "2026-12-22" → "22. 12. 2026"; anything else is dropped. */
private fun shortDate(iso: String): String? {
    val (y, m, d) = iso.split("-").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 } ?: return null
    return "$d. $m. $y"
}

@Composable
private fun AccessCard(requiresKey: Boolean, wheelchair: String?, isAid: Boolean) {
    val alternate = EuroklicTheme.variant != cz.euroklicmapa.data.prefs.DesignVariant.SOUCASNY
    val wheelchairLine = when (wheelchair) {
        "yes" -> t("Bezbariérový přístup do budovy: ano") to false
        "no" -> t("Bezbariérový přístup do budovy: ne") to true
        else -> null
    }
    if (!requiresKey && wheelchairLine == null) return
    Surface(
        border = contrastBorder(),
        color = EuroklicTheme.extended.key,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (requiresKey) {
                Text(
                    if (isAid) t("K použití potřebujete Euroklíč.") else t("Zamčeno – pro vstup je nutný Euroklíč."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = EuroklicTheme.extended.onKey,
                )
            }
            wheelchairLine?.let { (text, warn) ->
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (alternate) EuroklicTheme.extended.onKey
                        else if (warn) MaterialTheme.colorScheme.onErrorContainer else EuroklicTheme.extended.verifiedText,
                )
            }
        }
    }
}

@Composable
private fun ExpandableSection(label: String, value: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        TextButton(
            shape = EuroklicTheme.shapes.pill,
            onClick = { expanded = !expanded },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text(if (expanded) t("Zobrazit méně") else t("Zobrazit vše"))
        }
    }
}

/**
 * Shows the station floor plan as a tappable (fullscreen, pinch-zoom) image, not just a link out.
 * `cd.cz/planek/{id}` itself is an HTML page with the plan buried as base64 SVG inside inline JS
 * — backend's `api_floorplan.php?id=<location id>` already does that scrape server-side and
 * serves clean `image/svg+xml` (7-day HTTP cache), so this is a plain AsyncImage, same as any
 * photo. [sourceUrl] (cd.cz) stays as a small secondary link for the original page.
 */
@Composable
private fun FloorPlanSection(locationId: Int, sourceUrl: String) {
    var showViewer by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val imageUrl = "https://euroklic.odjezdy.online/api_floorplan.php?id=$locationId"

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            t("ORIENTAČNÍ PLÁNEK STANICE"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AsyncImage(
            model = imageUrl,
            contentDescription = t("Orientační plánek stanice — otevřít na celou obrazovku"),
            placeholder = painterResource(R.drawable.placeholder),
            error = painterResource(R.drawable.placeholder),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(EuroklicTheme.shapes.tile)
                .background(Color.White) // plans are white-background line art in both app themes
                .clickable(onClickLabel = t("Otevřít na celou obrazovku"), onClick = { showViewer = true })
                .semantics { role = Role.Button },
        )
        TextButton(
            shape = EuroklicTheme.shapes.pill,
            onClick = { uriHandler.openUri(sourceUrl) },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text(t("Zobrazit na cd.cz"), textDecoration = TextDecoration.Underline)
        }
    }

    if (showViewer) {
        PhotoViewerDialog(
            url = imageUrl,
            author = null,
            contentDescription = t("Orientační plánek stanice"),
            onDismiss = { showViewer = false },
        )
    }
}

@Composable
private fun ReportLink(webUrl: String?) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        shape = EuroklicTheme.shapes.pill,
        onClick = { uriHandler.openUri(webUrl ?: "https://euroklic.odjezdy.online/") },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        // "2.0" spec §37/29: split into two distinct actions — the structured in-app dialog
        // (ReportProblemRow, above) is now "Nahlásit problém"; this stays as the escape hatch
        // for edits the dialog doesn't cover (wrong name, merge duplicates, etc.).
        Text(t("Navrhnout úpravu na webu"), textDecoration = TextDecoration.Underline)
    }
}

/**
 * "2.0" spec §23/29 — structured problem report, replacing the old "open the web" link for the
 * common case. Login-gated like comments/photos (the endpoint requires Bearer, unlike anonymous
 * voting) since a report opens a moderation-queue item, not a public vote.
 */
@Composable
private fun ReportProblemRow(
    loggedIn: Boolean,
    sending: Boolean,
    onSubmit: (cz.euroklicmapa.data.model.ReportReason, String?, (Boolean) -> Unit) -> Unit,
    onRequestLogin: () -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    Surface(
        border = contrastBorder(),
        onClick = { if (loggedIn) showDialog = true else onRequestLogin() },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { role = Role.Button },
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                t("Nahlásit problém"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showDialog) {
        ReportProblemDialog(
            sending = sending,
            onDismiss = { showDialog = false },
            onSubmit = { reason, note ->
                onSubmit(reason, note) { success -> if (success) showDialog = false }
            },
        )
    }
}

@Composable
private fun ReportProblemDialog(
    sending: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (cz.euroklicmapa.data.model.ReportReason, String?) -> Unit,
) {
    var reason by remember { mutableStateOf<cz.euroklicmapa.data.model.ReportReason?>(null) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = { Text(t("Co je špatně?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                cz.euroklicmapa.data.model.ReportReason.entries.forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = reason == r,
                                role = Role.RadioButton,
                                enabled = !sending,
                                onClick = { reason = r },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = reason == r, onClick = null, enabled = !sending)
                        Text(r.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 1000) note = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text(t("Poznámka (nepovinné)")) },
                    minLines = 2,
                    enabled = !sending,
                )
                if (reason?.isPublic == true) {
                    Text(
                        t("Důvod se hned ukáže u místa, bez vašeho jména. Poznámku uvidí jen moderátor."),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                shape = EuroklicTheme.shapes.pill,
                enabled = reason != null && !sending,
                onClick = { reason?.let { onSubmit(it, note) } },
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp).semantics { contentDescription = t("Odesílám hlášení") },
                    )
                } else {
                    Text(t("Odeslat"))
                }
            }
        },
        dismissButton = {
            TextButton(shape = EuroklicTheme.shapes.pill, enabled = !sending, onClick = onDismiss) { Text(t("Zrušit")) }
        },
    )
}

@Composable
private fun PickupBody(pp: PickupPointEntity, userLocation: GeoPoint?) {
    val uriHandler = LocalUriHandler.current
    Hero(photoUrl = null, isPickup = true, name = pp.orgName)
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(pp.orgName, style = MaterialTheme.typography.headlineMedium, color = EuroklicTheme.extended.textStrong)
        SourceBadge(source = null, isPickup = true)
        DistanceCard(GeoPoint(pp.latitude, pp.longitude), userLocation)
        MiniMap(
            lat = pp.latitude,
            lon = pp.longitude,
            modifier = Modifier.fillMaxWidth().height(140.dp).clip(EuroklicTheme.shapes.card),
        )

        if (pp.precision == "approx") {
            NoticeCard(t("Přesná adresa není známá – poloha je jen přibližná (obec). Ověřte si ji předem."))
        }

        Section(t("Adresa"), pp.address)
        Section("Okres / kraj", listOfNotNull(pp.district, pp.kraj).joinToString(", ").ifBlank { null })
        Section(t("Telefon"), pp.phone)
        Section("E-mail", pp.email)
        Section(t("Otevírací doba"), pp.hours)

        NoticeCard(
            t("NRZP ČR od července 2026 dočasně pozastavila výdej nových Euroklíčů kvůli ") +
                t("chybějícímu financování. Než se vydáte, ověřte si aktuální stav."),
        )
        TextButton(
            shape = EuroklicTheme.shapes.pill,
            onClick = { uriHandler.openUri(KEY_STATUS_URL) },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text(t("Aktuální stav výdeje klíčů"), textDecoration = TextDecoration.Underline)
        }
    }
}

@Composable
// Neutral, not primary-filled — "2.0" spec's point stands: primary is reserved for the one CTA
// (Navigovat), not spent on a metadata card. Distance still reads as the loudest number on the
// screen through type size/weight alone (headlineSmall/Bold), not through a colored box.
private fun DistanceCard(target: GeoPoint, userLocation: GeoPoint?) {
    val meters = userLocation?.let { distanceBetween(target, it) } ?: return
    Surface(
        border = contrastBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = EuroklicTheme.shapes.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                formatDistance(meters),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = EuroklicTheme.extended.textStrong,
            )
            Text(
                t("%s pěšky\nvzdušnou čarou, přibližně", formatWalkingTime(meters)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Community notes — mirrors the website's list (web renders the same in the map popup). Read
 * is approved-only; the composer at the bottom posts through the moderation queue, so a fresh
 * comment won't show here immediately. Logged-out users get a "log in" button instead.
 */
@Composable
private fun CommentsSection(
    comments: List<WcComment>?,
    loggedIn: Boolean,
    posting: Boolean,
    onSubmit: (String) -> Unit,
    onRequestLogin: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            t("Komentáře"),
            style = MaterialTheme.typography.titleMedium,
            color = EuroklicTheme.extended.textStrong,
        )
        val list = comments.orEmpty()
        if (list.isEmpty()) {
            Text(
                t("Zatím žádné komentáře."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        list.forEach { c ->
            Surface(
                border = contrastBorder(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = EuroklicTheme.shapes.tile,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            c.author,
                            style = MaterialTheme.typography.labelLarge,
                            color = EuroklicTheme.extended.textStrong,
                        )
                        c.created_at?.let {
                            Text(
                                formatDate(it),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        c.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        CommentComposer(
            loggedIn = loggedIn,
            posting = posting,
            onSubmit = onSubmit,
            onRequestLogin = onRequestLogin,
        )
    }
}

@Composable
private fun CommentComposer(
    loggedIn: Boolean,
    posting: Boolean,
    onSubmit: (String) -> Unit,
    onRequestLogin: () -> Unit,
) {
    if (!loggedIn) {
        OutlinedButton(
            shape = EuroklicTheme.shapes.pill,
            onClick = onRequestLogin,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(t("Přihlásit se a přidat komentář"))
        }
        return
    }
    var text by rememberSaveable { mutableStateOf("") }
    val trimmedLen = text.trim().length
    val lenError = text.isNotEmpty() && trimmedLen !in 3..2000
    val canSend = trimmedLen in 3..2000 && !posting
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            label = { Text(t("Přidat komentář")) },
            isError = lenError,
            enabled = !posting,
            // Counter as supportingText → TalkBack reads it as part of the field, and
            // Material colours it with the error state automatically.
            supportingText = {
                Text("$trimmedLen/2000", modifier = Modifier.fillMaxWidth())
            },
        )
        Button(
            shape = EuroklicTheme.shapes.pill,
            onClick = {
                onSubmit(text)
                text = ""
            },
            enabled = canSend,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            if (posting) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(18.dp)
                        .semantics { contentDescription = t("Odesílám komentář") },
                )
            } else {
                Text(t("Odeslat"))
            }
        }
    }
}

/** `"2026-08-28 04:31:45"` → `"28. 8. 2026"` (same date-only display as the web). */
private fun formatDate(raw: String): String {
    val (y, m, d) = raw.substringBefore(" ").split('-')
    val yv = y.toIntOrNull() ?: return raw.substringBefore(" ")
    val mv = m.toIntOrNull() ?: return raw.substringBefore(" ")
    val dv = d.toIntOrNull() ?: return raw.substringBefore(" ")
    return "$dv. $mv. $yv"
}

@Composable
private fun Section(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * ČD stations only. [hall] is the station-hall opening hours (`opening_hours` — since 2026-09-09
 * primarily scraped per-day from Správa železnic, cd.cz as fallback); [wc] is WC-specific hours
 * (`wc_opening_hours`, still cd.cz-sourced, ~6 stations, usually narrower). We show the WC hours
 * when present, otherwise the hall hours, and a small "Otevřeno" / "Zavřeno" chip when
 * [parseOpeningHours] is confident. [sanitizeStationHours] strips the "UPOZORNĚNÍ: Mimořádná
 * změna…" tails a few cd.cz-sourced rows still carry.
 */
@Composable
private fun OpeningHoursSection(hall: String?, wc: String?, isAid: Boolean) {
    val cleanWc = sanitizeStationHours(wc)
    val cleanHall = sanitizeStationHours(hall)
    val showWc = cleanWc != null
    val body = cleanWc ?: cleanHall
    if (body == null) {
        // Say it, instead of leaving people to wonder whether they overlooked it.
        if (!isAid) {
            Text(
                t("Otevírací dobu neznáme."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val label = if (showWc) t("OTEVÍRACÍ DOBA WC") else t("OTEVÍRACÍ DOBA STANICE")

    val state = remember(body) {
        parseOpeningHours(body)?.statusAt(Calendar.getInstance()) ?: OpenState.UNKNOWN
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state != OpenState.UNKNOWN) {
                val open = state == OpenState.OPEN
                Text(
                    if (open) t("Otevřeno") else t("Zavřeno"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (open) EuroklicTheme.extended.onSuccess else MaterialTheme.colorScheme.onError,
                    modifier = Modifier
                        .clip(EuroklicTheme.shapes.pill)
                        .background(
                            if (open) EuroklicTheme.extended.success else MaterialTheme.colorScheme.error,
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                        // Bare "Otevřeno" has no context for TalkBack — spell out it's a status.
                        .semantics {
                            contentDescription = if (open) t("Stav: otevřeno") else t("Stav: zavřeno")
                        },
                )
            }
        }
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(
            t("Zdroj: ČD"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A11 — shown only on the WC detail when the place is REPORTED *and* the user is within ~75 m.
 * Points at the same `onVote` the [VoteRow] below uses; the row stays too (this is a nudge).
 */
@Composable
private fun VerifyPresenceCard(voting: Boolean, onVote: (Boolean) -> Unit) {
    Surface(
        border = contrastBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                t("Jste na místě? Ověřte, jestli je WC funkční."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactVoteButton(
                    text = t("Funguje"),
                    tint = EuroklicTheme.extended.success,
                    enabled = !voting,
                    onClick = { onVote(true) },
                    contentDescription = t("Ověřit, že WC funguje"),
                    modifier = Modifier.weight(1f),
                )
                CompactVoteButton(
                    text = t("Nefunguje"),
                    tint = MaterialTheme.colorScheme.error,
                    enabled = !voting,
                    onClick = { onVote(false) },
                    contentDescription = t("Nahlásit, že WC nefunguje"),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CompactVoteButton(
    text: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        border = contrastBorder(),
        onClick = onClick,
        enabled = enabled,
        shape = EuroklicTheme.shapes.small,
        color = tint.copy(alpha = 0.12f),
        contentColor = if (tint == EuroklicTheme.extended.success) EuroklicTheme.extended.verifiedText
            else MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** After "Nejde odemknout": which of three plain things happened. Sent as a problem report (login needed). */
@Composable
private fun WhyNotDialog(
    loggedIn: Boolean,
    sending: Boolean,
    onPick: (cz.euroklicmapa.data.model.ReportReason) -> Unit,
    onLogin: () -> Unit,
    onDismiss: () -> Unit,
) {
    val choices = listOf(
        cz.euroklicmapa.data.model.ReportReason.KEY_BROKEN to t("Zamčeno, klíč nepomohl"),
        cz.euroklicmapa.data.model.ReportReason.OUT_OF_ORDER to t("Mimo provoz"),
        cz.euroklicmapa.data.model.ReportReason.NOT_FOUND to t("Toaleta tam není"),
    )
    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = { Text(t("Co se stalo?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (loggedIn) t("Váš hlas je započítaný. Když vyberete důvod, hned se ukáže u místa, bez vašeho jména.")
                    else t("Váš hlas je započítaný. Důvod můžeme přijmout jen od přihlášených."),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (loggedIn) {
                    choices.forEach { (reason, label) ->
                        OutlinedButton(
                            onClick = { onPick(reason) },
                            enabled = !sending,
                            shape = EuroklicTheme.shapes.tile,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(label, style = MaterialTheme.typography.titleSmall) }
                    }
                }
            }
        },
        confirmButton = {
            if (!loggedIn) TextButton(onClick = onLogin) { Text(t("Přihlásit se")) }
        },
        dismissButton = {
            TextButton(enabled = !sending, onClick = onDismiss) { Text(if (loggedIn) t("Přeskočit") else t("Hotovo")) }
        },
    )
}

@Composable
private fun VoteRow(
    myVote: Boolean?,
    voting: Boolean,
    message: String?,
    isAid: Boolean,
    onVote: (Boolean) -> Unit,
) {
    val ok = EuroklicTheme.extended.success
    val err = MaterialTheme.colorScheme.error
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (isAid) t("Vyzkoušeli jste toto místo?") else t("Vyzkoušeli jste toto WC?"),
            style = MaterialTheme.typography.titleMedium,
            color = EuroklicTheme.extended.textStrong,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VoteButton(
                text = if (isAid) t("Funguje") else t("Jde odemknout"),
                tint = ok,
                icon = Icons.Rounded.ThumbUpOffAlt,
                iconSelected = Icons.Rounded.ThumbUp,
                selected = myVote == true,
                enabled = !voting,
                onClick = { onVote(true) },
                modifier = Modifier.weight(1f),
            )
            VoteButton(
                text = if (isAid) t("Nefunguje") else t("Nejde odemknout"),
                tint = err,
                icon = Icons.Rounded.ThumbDownOffAlt,
                iconSelected = Icons.Rounded.ThumbDown,
                selected = myVote == false,
                enabled = !voting,
                onClick = { onVote(false) },
                modifier = Modifier.weight(1f),
            )
        }
        val note = message ?: if (myVote != null) t("Děkujeme, váš hlas pomáhá dalším lidem.") else null
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun VoteButton(
    text: String,
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconSelected: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Always visibly a button with an icon AND words (colour is never the only signal).
    // Filled once it is my vote; otherwise a light tint of its colour.
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = EuroklicTheme.shapes.tile,
        color = if (selected) tint else tint.copy(alpha = 0.14f),
        contentColor = when {
            selected -> if (tint == EuroklicTheme.extended.success) EuroklicTheme.extended.onSuccess
                else MaterialTheme.colorScheme.onError
            else -> MaterialTheme.colorScheme.onSurface
        },
        border = contrastBorder() ?: if (selected) null else BorderStroke(EuroklicTheme.shapes.outlineWidth, tint.copy(alpha = 0.5f)),
        modifier = modifier.heightIn(min = 60.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (selected) iconSelected else icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(8.dp))
            Text(text, style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/** Secondary action under the vote buttons ("Přidat fotku", "Více informací"): outlined, 52 dp tall. */
@Composable
private fun DetailActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = { if (!loading) onClick() },
        shape = EuroklicTheme.shapes.tile,
        modifier = modifier.heightIn(min = 52.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp).semantics { contentDescription = t("Nahrávám fotku") },
            )
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun NoticeCard(text: String) {
    Surface(
        border = contrastBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SourceGlyph(source = "user", isPickup = false, size = 10, modifier = Modifier.padding(top = 5.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun NavigateBar(
    modes: List<NavMode>,
    selected: NavMode,
    onSelect: (NavMode) -> Unit,
    walkingMinutes: Int?,
    tooFarKm: String?,
    onClick: (NavMode) -> Unit,
    onJourney: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        border = contrastBorder(),
        color = EuroklicTheme.extended.cardSurface,
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // One primary action: close enough to walk = walking directions, otherwise our public-transport planner.
            // The other option stays as a quieter button; one short line underneath says why.
            val walk = NavMode.WALKING in modes
            val primaryColors = ButtonDefaults.buttonColors(
                containerColor = EuroklicTheme.extended.brandButton,
                contentColor = EuroklicTheme.extended.onBrandButton,
            )
            val walkLabel = t("Pěšky") + (walkingMinutes?.let { " · ~$it min" } ?: "")
            if (walk) {
                Button(
                    shape = EuroklicTheme.shapes.pill,
                    onClick = { onSelect(NavMode.WALKING); onClick(NavMode.WALKING) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    colors = primaryColors,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(walkLabel, style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    shape = EuroklicTheme.shapes.pill,
                    onClick = onJourney,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(t("Spojení MHD"), style = MaterialTheme.typography.titleSmall)
                }
            } else {
                Button(
                    shape = EuroklicTheme.shapes.pill,
                    onClick = onJourney,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    colors = primaryColors,
                ) {
                    Icon(Icons.Rounded.DirectionsBus, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(t("Spojení MHD"), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    shape = EuroklicTheme.shapes.pill,
                    onClick = { onClick(selected) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Directions, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(t("Navigovat v Mapách"), style = MaterialTheme.typography.titleSmall)
                }
            }
            val note = when {
                walk -> t("Orientační čas, bezbariérovost cesty není ověřená.")
                tooFarKm != null -> t("Pěšky %s, to je moc daleko.", tooFarKm)
                else -> null
            }
            note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
