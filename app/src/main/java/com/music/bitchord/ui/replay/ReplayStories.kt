package com.music.bitchord.ui.replay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.MeshPalette
import com.music.bitchord.ui.player.rememberArtworkColors
import com.music.bitchord.ui.theme.AccentRed
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The Replay as a run of full-screen cards you tap through.
 *
 * ## Why a story rather than a scroll
 *
 * The page below this already has every number on it, ranked and scrollable, and
 * that is the right shape for looking something up. It is the wrong shape for
 * being *told* something: a scroll gives every fact the same weight and lets the
 * eye run past the one that matters. A story gives each fact the whole screen
 * and a few seconds of nobody else's attention.
 *
 * ## The layout
 *
 * Every card is the same three bands, which is what makes eight of them read as
 * one piece rather than eight designs: a sentence at the top with the number in
 * it set bold, the thing that sentence is about in the middle, and the share
 * button at the bottom. The sentence carries the meaning, so a card that has
 * lost its artwork to a slow connection still says something.
 *
 * ## The mechanics people already know
 *
 * Tap the right of the screen to move on, the left to go back, hold anywhere to
 * stop the clock, swipe to move by hand, back or the cross to leave. None of it
 * is explained on screen: it is the same everywhere, and explaining it would be
 * the first thing on a page whose whole job is to be effortless.
 *
 * The auto-advance stops at the last card rather than closing — closing on a
 * timer takes the share button away from someone reaching for it.
 */
@Composable
fun ReplayStories(
    summary: ReplaySummary,
    start: ReplayStoryPage,
    onClose: () -> Unit,
    /** Shares the card that was on screen when the button was pressed. */
    onShare: (ReplayStoryPage) -> Unit,
    /**
     * Holds the clock while something is up in front of the story.
     *
     * The share sheet is the case: it covers the lower half of the card, takes a
     * second to draw its picture, and behind it the story was still counting
     * down — so by the time anyone had chosen an app, the card they were sending
     * was two cards further on than the one on screen.
     */
    paused: Boolean = false,
) {
    // A category with nothing in it has no card: an empty page in the middle of
    // a story reads as the app having lost something.
    val pages = remember(summary) {
        ReplayStoryPage.ordered.filter { page ->
            when (page) {
                ReplayStoryPage.ALBUMS -> summary.albums.isNotEmpty()
                ReplayStoryPage.GENRES -> summary.genres.isNotEmpty()
                else -> true
            }
        }
    }
    val pagerState = rememberPagerState(
        initialPage = pages.indexOf(start).coerceAtLeast(0),
        pageCount = { pages.size },
    )
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val current by remember { derivedStateOf { pagerState.settledPage } }

    /**
     * Where a tap sends the story.
     *
     * Two things here are the fix for two separate bugs, and both come from a
     * tap and the auto-advance being able to move the pager at the same time.
     *
     *  - **The step is taken from [PagerState.settledPage], not `currentPage`.**
     *    `currentPage` flips to the destination halfway through a scroll, so a
     *    tap landing during the auto-advance was computing "next" from the page
     *    the story was already on its way to — and skipping one. `settledPage`
     *    is the last page that actually came to rest, so the worst a mistimed
     *    tap can do is ask for the transition already in flight.
     *  - **It snaps rather than animating.** An `animateScrollToPage` that gets
     *    cancelled mid-flight — which is exactly what a second scroll request
     *    does to it — leaves the pager wherever it had got to, which is the
     *    story sitting between two cards with neither readable. A snap has no
     *    in-between state to be interrupted in. It is also what every story
     *    player does: tapping is meant to feel like turning a page, not like
     *    starting a transition.
     */
    fun goTo(target: Int, animate: Boolean) {
        val next = target.coerceIn(0, pages.lastIndex)
        scope.launch {
            progress.snapTo(0f)
            if (animate) pagerState.animateScrollToPage(next) else pagerState.scrollToPage(next)
        }
    }

    fun step(forward: Boolean) {
        val currentPage = pagerState.settledPage
        // On the last slide, forward tap closes the replay instead of staying put.
        if (forward && currentPage == pages.lastIndex) {
            scope.launch { onClose() }
            return
        }
        goTo(currentPage + if (forward) 1 else -1, animate = false)
    }

    LaunchedEffect(current) { progress.snapTo(0f) }
    LaunchedEffect(current, held, paused) {
        if (held || paused) return@LaunchedEffect
        // On the final slide: animate progress to 1f then close the replay.
        if (current == pages.lastIndex) {
            progress.animateTo(1f, tween(PAGE_MILLIS.toInt(), easing = LinearEasing))
            scope.launch { onClose() }
            return@LaunchedEffect
        }
        // Resumed from where the hold left it rather than restarted, so letting
        // go doesn't hand back a card that was nearly finished.
        val remaining = ((1f - progress.value) * PAGE_MILLIS).toInt().coerceAtLeast(0)
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        // Handed to [goTo] rather than scrolled from here, and that is the whole
        // fix for a card that stopped three-quarters of the way across on its
        // own but slid cleanly when tapped. This effect is keyed on the current
        // page; `animateScrollToPage` flips that key at the halfway mark, which
        // cancels the effect — and with it the very animation that flipped it.
        // The pager was left wherever the cancellation caught it. [goTo] runs on
        // the composition's scope, which the page change has no bearing on.
        goTo(current + 1, animate = true)
    }


    val page = pages.getOrElse(current) { ReplayStoryPage.INTRO }
    // The three cards with a middle band are one set, so they are the exception
    // to the rotation below: they take the colour of the record that defined the
    // period — the same artwork the Replay page itself is washed in — and none
    // of the per-card hue shift, so the ring, the curve and the figure are drawn
    // on the same ground. Every other card keeps its own colour.
    val banded = page in BAND_PAGES
    val artwork = if (banded) summary.storyArtwork(ReplayStoryPage.SONGS) else summary.storyArtwork(page)
    val palette = rememberArtworkColors(artwork).rotated(if (banded) 0f else storyHue(page))

    // The system bars are kept outside the frame rather than padded for inside
    // it: the card is a fixed canvas and its own margins are part of the
    // design, so an inset applied within would move the headline on one phone
    // and not another. Fitting the whole card into the safe area instead leaves
    // it identical everywhere and puts the letterboxing where the bars are.
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        StoryFrame {
            Stage(
                pages = pages,
                pagerState = pagerState,
                summary = summary,
                current = current,
                progress = progress,
                onHold = { held = it },
                onStep = ::step,
                onClose = onClose,
                onShare = onShare,
                palette = palette,
                artwork = artwork,
                page = page,
            )
        }
    }
}

/**
 * Holds a story to 9:16 whatever shape the screen is.
 *
 * A story is a fixed canvas, not a responsive layout: the type sizes, the
 * collage offsets and the room the headline is allowed are all set against one
 * set of proportions, and a 20:9 phone stretches that into a column with a hole
 * in the middle while a tablet flattens it. It is also the shape the shared
 * image comes out as, so a card the user sends looks like the card they were
 * looking at when they tapped share.
 *
 * Fitted rather than filled — whichever of width and height runs out first is
 * the one that sets the size, and the rest is black. Letterboxing is the honest
 * failure here: cropping would take the headline or the share button off the
 * edge of the screen on the exact devices most likely to be running this.
 */
@Composable
internal fun StoryFrame(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val fitsByWidth = maxWidth / maxHeight < STORY_ASPECT
        Box(
            Modifier
                .then(if (fitsByWidth) Modifier.fillMaxWidth() else Modifier.fillMaxHeight())
                .aspectRatio(STORY_ASPECT),
        ) {
            content()
        }
    }
}

/** The story card itself, inside whatever box [StoryFrame] gave it. */
@Composable
private fun Stage(
    pages: List<ReplayStoryPage>,
    pagerState: PagerState,
    summary: ReplaySummary,
    current: Int,
    progress: Animatable<Float, *>,
    onHold: (Boolean) -> Unit,
    onStep: (Boolean) -> Unit,
    onClose: () -> Unit,
    onShare: (ReplayStoryPage) -> Unit,
    palette: MeshPalette,
    artwork: String?,
    page: ReplayStoryPage,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF17171A))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onHold(true)
                        tryAwaitRelease()
                        onHold(false)
                    },
                    // Supplied, and deliberately empty. Without an
                    // `onLongPress`, `detectTapGestures` has no notion of a long
                    // press at all and reports every press-and-release as a tap
                    // — so holding to pause the story turned the page the
                    // instant the finger came off it, which is the opposite of
                    // what holding is for. Handing it a callback is what makes
                    // it draw the line at the long-press timeout.
                    onLongPress = {},
                    // Every tap is a step; where it lands is worked out in
                    // [ReplayStories.step], which owns the pager.
                    onTap = { offset -> onStep(offset.x >= size.width * BACK_ZONE) },
                )
            },
    ) {
        // The soft colour behind everything, drawn from whatever the card is
        // about and rotated per card — so no two backdrops in the run are the
        // same colour. Keyed on the page as well as the artwork, or a card
        // sharing a cover with the one before it would not crossfade at all.
        MeshGradientBackground(palette = palette, trackKey = page.name, animated = false)
        // Enough ink for white type, weighted to the top where the headline sits
        // and to the foot where the controls do.
        //
        // Lighter than it looks like it should be, because the mesh carries a
        // vertical scrim of its own and the two stack: at the weights this
        // started on, the lower half of every card came out near black and the
        // backdrop read as a glow at the top rather than as a colour the card
        // was painted in.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.45f),
                        0.35f to Color.Black.copy(alpha = 0.10f),
                        1.0f to Color.Black.copy(alpha = 0.34f),
                    ),
                ),
        )

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { index ->
            StoryPage(page = pages[index], summary = summary, onShare = onShare)
        }

        StoryChrome(
            label = summary.localizedLabel(LocalContext.current),
            count = pages.size,
            current = current,
            progress = progress.value,
            onClose = onClose,
        )
    }
}

/**
 * The furniture that doesn't move between cards: the cross, the run of progress
 * segments, and the two words saying what this is.
 *
 * Drawn over the pager rather than inside each page so it stays put while the
 * cards slide under it — a header that swipes with its page reads as eight
 * headers rather than one.
 */
@Composable
private fun StoryChrome(
    label: String,
    count: Int,
    current: Int,
    progress: Float,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.close_replay),
                tint = Color.White,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(4.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(count) { index ->
                Segment(
                    fraction = when {
                        index < current -> 1f
                        index > current -> 0f
                        else -> progress
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                // "Replay'26" for a year, which is the shape everyone knows this
                // by. A month or "All time" has no two-digit form and is spelt
                // out rather than truncated into nonsense.
                text = if (label.length == 4 && label.all { it.isDigit() }) {
                    "Replay ${label.takeLast(2)}"
                } else {
                    "Replay · $label"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.W700,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            // The mark and the word together, the way the card carries it.
            Icon(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(width = 26.dp, height = 17.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "Nuta",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.W700,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
internal fun Segment(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(2.5.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.28f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(2.5.dp)
                .background(Color.White),
        )
    }
}

// ── One card ────────────────────────────────────────────────────────────────

@Composable
private fun StoryPage(
    page: ReplayStoryPage,
    summary: ReplaySummary,
    onShare: (ReplayStoryPage) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = CHROME_HEIGHT, bottom = 18.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize()) {
                val headline = summary.storyHeadline(LocalContext.current, page)
                when (page) {
                    ReplayStoryPage.INTRO -> Intro(summary, headline)
                    ReplayStoryPage.MINUTES -> Minutes(summary, headline)
                    ReplayStoryPage.SONGS ->
                        Leaderboard(summary, page, headline, summary.songRows(STORY_ROWS), circular = false)
                    ReplayStoryPage.ARTISTS ->
                        Leaderboard(summary, page, headline, summary.artistRows(STORY_ROWS), circular = true)
                    ReplayStoryPage.ALBUMS ->
                        Leaderboard(summary, page, headline, summary.albumRows(STORY_ROWS), circular = false)
                    ReplayStoryPage.GENRES -> Genres(summary, headline)
                    ReplayStoryPage.HABITS -> Habits(summary, headline)
                    ReplayStoryPage.SUMMARY -> Recap(summary, headline)
                }
            }
        }
        // The share button is on every card, not only the last one: the card
        // somebody wants to send is whichever one surprised them, and making
        // them sit through the rest to reach a button is how a share doesn't
        // happen. It sends *this* card — the one being looked at — because that
        // is the one that prompted the tap; the whole-Replay picture is what the
        // button at the foot of the Replay page produces.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable { onShare(page) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = stringResource(R.string.share_my_replay),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * The sentence at the top of every card.
 *
 * Two weights in one line rather than a heading and a subheading, which is what
 * lets the number be the loud part of an ordinary sentence instead of a figure
 * with a caption under it. [parts] pairs each run of text with whether it is the
 * emphasised one.
 */
@Composable
private fun Headline(parts: List<HeadlineRun>) {
    Text(
        text = buildAnnotatedString {
            parts.forEach { run ->
                withStyle(
                    SpanStyle(
                        fontWeight = if (run.bold) FontWeight.W800 else FontWeight.W600,
                        color = if (run.bold) Color.White else Color.White.copy(alpha = 0.62f),
                    ),
                ) { append(run.text) }
            }
        },
        style = MaterialTheme.typography.displayLarge,
        fontSize = 30.sp,
        lineHeight = 37.sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

// ── The middle band ─────────────────────────────────────────────────────────

/**
 * The ink the three cards with a middle band are drawn in.
 *
 * One palette for Genres, Habits and Recap, built once per card off the app's
 * own accent, so the ring, the curve and the figure read as one family: [accent]
 * for whatever the card is answering, [ink] for the marks that carry the data,
 * and two muted steps for everything that is only a caption.
 *
 * Every second tone is mixed from those rather than picked, which is the
 * difference between three cards that match and three cards that happen to be
 * violet on the same day.
 */
private class StoryInk(private val accentColor: Color) {
    /** Whatever the card is answering: the lead ring segment, the peak, the glow. */
    val accent: Color = accentColor

    /** The data itself: the curve's line, the top of the figure. */
    val ink: Color = lerp(Color.White, accentColor, 0.22f)

    /** The figure's foot, where its gradient lands. */
    val inkDeep: Color = lerp(Color.White, accentColor, 0.46f)

    /** A caption that names something. */
    val label: Color = Color.White.copy(alpha = 0.42f)

    /** A caption that is read rather than named: the ring's centre, the foot line. */
    val muted: Color = Color.White.copy(alpha = 0.55f)

    /** The quietest step: every hairline on the three cards. */
    val faint: Color = Color.White.copy(alpha = 0.10f)

    /** The axis a chart sits on, a touch above a hairline. */
    val axis: Color = Color.White.copy(alpha = 0.16f)

    /** Axis labels. */
    val tick: Color = Color.White.copy(alpha = 0.35f)

    /** The peak's own name, the one label allowed to be loud. */
    val labelStrong: Color = Color.White.copy(alpha = 0.85f)

    /** Ring segments step down from the accent; they never leave it. */
    fun segment(index: Int): Color = if (index == 0) {
        accent
    } else {
        accent.copy(alpha = (0.52f - index * 0.09f).coerceAtLeast(0.14f))
    }
}

@Composable
private fun storyInk(): StoryInk = remember(AccentRed) { StoryInk(AccentRed) }

/**
 * The one small-caps style the three cards use.
 *
 * Only the size ever changes — a grid cell has less room than a band label —
 * so the tracking and the weight stay identical and the captions read as one
 * voice wherever they land.
 */
@Composable
private fun labelStyle(size: TextUnit = 9.5.sp) = MaterialTheme.typography.labelSmall.copy(
    fontSize = size,
    lineHeight = (size.value + 2.5f).sp,
    letterSpacing = 1.9.sp,
    fontWeight = FontWeight.W600,
)

/**
 * The small-caps line that says what a card's middle band is showing.
 *
 * The label cut with its tracking opened up, which is the one typographic move
 * that separates a caption from a heading at this size — and the only kind of
 * text on these cards that is allowed to be quiet.
 */
@Composable
private fun StoryLabel(text: String, ink: StoryInk) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = labelStyle(),
        color = ink.label,
    )
}

/** A rule at the weight a printed one would be, rather than a divider. */
@Composable
private fun Hairline(color: Color) {
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(color))
}

/**
 * The soft light a card's figure sits in.
 *
 * Taken from the shared accent rather than from the artwork, and kept at the
 * edge of visible: it is there to lift the figure off the mesh behind it, not to
 * be looked at. Same footprint as the figure itself, so it costs the card no
 * height it would not otherwise have.
 */
@Composable
private fun FocalGlow(ink: StoryInk, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension * 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ink.accent.copy(alpha = 0.22f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

/**
 * Each genre's share of the period, as a ring.
 *
 * Built from [ReplayRow.ms] — the same minutes the rows under it print — so the
 * picture and the figures can never tell different stories, and measured against
 * every genre in the summary rather than against the five the card has room to
 * name: the unlit stretch of the ring is the rest of the mix, so the shape is
 * never a lie about what it leaves out. The first segment is the accent and the
 * rest step down through it, which is how one genre reads as the answer without
 * a legend saying so.
 *
 * Genre minutes are counted per artist tag and overlap, so this is the mix of
 * the genres rather than a partition of the listening time — which is what the
 * rows underneath have always meant too.
 */
@Composable
private fun GenreRing(rows: List<ReplayRow>, total: Long, ink: StoryInk, modifier: Modifier = Modifier) {
    if (total <= 0L || rows.isEmpty()) return
    val lead = rows.first()
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            drawArc(
                color = ink.faint,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
            )
            var start = -90f
            rows.forEachIndexed { index, row ->
                val sweep = 360f * row.ms.toFloat() / total.toFloat()
                drawArc(
                    color = ink.segment(index),
                    startAngle = start + RING_GAP / 2f,
                    sweepAngle = (sweep - RING_GAP).coerceAtLeast(0f),
                    useCenter = false,
                    style = Stroke(width = stroke),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${(lead.ms * 100.0 / total).roundToInt()}%",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = (34f * NUMERAL_TRACKING).sp,
                ),
                color = ink.ink,
            )
            Text(
                text = lead.title.uppercase(Locale.getDefault()),
                style = labelStyle(),
                color = ink.muted,
            )
        }
    }
}

/**
 * The period's listening, hour by hour.
 *
 * [hours] is the summary's own `hourOfDay`, so every point on this line was
 * measured. The hours are not drawn at equal visual weight: the four a listener
 * actually names are labelled and the rest are simply the shape between them,
 * because twenty-four labels would be a spreadsheet.
 */
@Composable
private fun HourCurve(hours: List<Long>, ink: StoryInk, modifier: Modifier = Modifier) {
    val peak = hours.maxOrNull() ?: 0L
    if (hours.size < 24 || peak <= 0L) return
    val peakHour = hours.indexOf(peak)
    val context = LocalContext.current
    BoxWithConstraints(modifier) {
        val tickGap = 22.dp
        val topInset = 20.dp
        val stepX = maxWidth / 23f
        Canvas(Modifier.fillMaxSize()) {
            val baseY = size.height - tickGap.toPx()
            val plotTop = topInset.toPx()
            fun x(i: Int) = stepX.toPx() * i
            fun y(v: Long) = baseY - (v.toFloat() / peak.toFloat()) * (baseY - plotTop)
            val line = Path()
            hours.forEachIndexed { i, v ->
                if (i == 0) line.moveTo(x(i), y(v)) else line.lineTo(x(i), y(v))
            }
            val area = Path()
            area.addPath(line)
            area.lineTo(x(hours.lastIndex), baseY)
            area.lineTo(x(0), baseY)
            area.close()
            drawPath(
                area,
                Brush.verticalGradient(
                    listOf(ink.accent.copy(alpha = 0.30f), Color.Transparent),
                    startY = plotTop,
                    endY = baseY,
                ),
            )
            drawPath(
                line,
                ink.ink,
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(ink.axis, Offset(0f, baseY), Offset(size.width, baseY), strokeWidth = 0.5.dp.toPx())
            val px = x(peakHour)
            val py = y(peak)
            drawLine(
                ink.axis,
                Offset(px, py),
                Offset(px, baseY),
                strokeWidth = 0.75.dp.toPx(),
            )
            drawCircle(ink.accent, radius = 3.6.dp.toPx(), center = Offset(px, py))
            drawCircle(
                ink.accent.copy(alpha = 0.28f),
                radius = 7.dp.toPx(),
                center = Offset(px, py),
                style = Stroke(width = 0.75.dp.toPx()),
            )
        }
        listOf(0 to "12 AM", 6 to "6 AM", 12 to "12 PM", 18 to "6 PM", 23 to "11 PM").forEach { (hour, label) ->
            Text(
                text = label,
                style = labelStyle(9.sp),
                color = ink.tick,
                maxLines = 1,
                textAlign = when (hour) {
                    0 -> TextAlign.Start
                    23 -> TextAlign.End
                    else -> TextAlign.Center
                },
                modifier = Modifier
                    .width(52.dp)
                    .offset(
                        x = (stepX * hour - 26.dp).coerceIn(0.dp, maxWidth - 52.dp),
                        y = maxHeight - 13.dp,
                    ),
            )
        }
        // The peak, named once, where the dot is.
        Text(
            text = formatHour(context, peakHour),
            style = labelStyle(),
            color = ink.labelStrong,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier
                .width(64.dp)
                .offset(
                    x = (stepX * peakHour - 58.dp).coerceIn(0.dp, maxWidth - 64.dp),
                    y = 0.dp,
                ),
        )
    }
}

// ── The cards ───────────────────────────────────────────────────────────────

/**
 * How much of the period one artist took.
 *
 * The hero above already says who and how long; what a card cannot say by
 * naming a number is whether that is a lot, and the only thing that answers it
 * is the whole. Every artist's minutes belong to that artist alone, so this is a
 * partition of the listening time rather than a slice of something overlapping,
 * and the share can be read literally.
 */
@Composable
private fun ArtistShareBand(summary: ReplaySummary, ink: StoryInk) {
    val context = LocalContext.current
    val lead = summary.artists.firstOrNull() ?: return
    if (summary.totalMs <= 0L) return
    val share = lead.ms.toFloat() / summary.totalMs.toFloat()
    StoryLabel(stringResource(R.string.replay_artist_share), ink)
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        ShareFigure(shareText(share), ink)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    R.string.replay_of_what_you_played,
                    formatListening(context, summary.totalMs),
                ),
                style = bandCaption(),
                color = ink.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(9.dp))
            ShareTrack(share, ink)
        }
    }
}

/**
 * The two plays counts that make the total mean something.
 *
 * A thousand plays sounds like a lot until it is divided by the songs it came
 * from, and the bar is what shows the division: the top song against the
 * average, on one scale, which is the whole of what "on repeat" looks like.
 */
@Composable
private fun PlaysBand(summary: ReplaySummary, ink: StoryInk) {
    val lead = summary.songs.firstOrNull() ?: return
    if (summary.totalPlays <= 0 || summary.distinctSongs <= 0) return
    val top = lead.plays.coerceAtLeast(1)
    val average = summary.totalPlays.toFloat() / summary.distinctSongs.toFloat()
    StoryLabel(stringResource(R.string.replay_plays_per_song), ink)
    Spacer(Modifier.height(6.dp))
    PlaysBar(
        label = stringResource(R.string.replay_top_song_row),
        value = grouped(top.toLong()),
        fraction = 1f,
        ink = ink,
    )
    PlaysBar(
        label = stringResource(R.string.replay_average_song),
        value = String.format(Locale.US, "%.1f", average),
        fraction = average / top.toFloat(),
        ink = ink,
    )
}

/**
 * How far the top five albums reach into the period.
 *
 * Five segments and then the unlit rest, the same way the genre ring leaves its
 * remainder dark: the card names five and the bar shows how much of the whole
 * those five are, so the shape cannot flatter them by measuring them only
 * against each other.
 */
@Composable
private fun AlbumShareBand(summary: ReplaySummary, ink: StoryInk) {
    if (summary.totalMs <= 0L) return
    val top = summary.albums.take(5)
    if (top.isEmpty()) return
    val held = top.sumOf { it.ms }
    if (held <= 0L) return
    val share = held.toFloat() / summary.totalMs.toFloat()
    StoryLabel(
        stringResource(R.string.replay_top_albums, grouped(top.size.toLong())),
        ink,
    )
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        ShareFigure(shareText(share), ink)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.replay_of_your_listening),
                style = bandCaption(),
                color = ink.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(9.dp))
            StackedTrack(top.map { it.ms.toFloat() / summary.totalMs.toFloat() }, ink)
        }
    }
}

/** A share as it is printed: never "0%", which reads as nothing rather than little. */
private fun shareText(share: Float): String {
    val percent = (share * 100f).roundToInt()
    return if (percent < 1) "<1%" else "$percent%"
}

/** The figure at the head of a band, in the same ink and tracking as the card's own. */
@Composable
private fun ShareFigure(text: String, ink: StoryInk) {
    Text(
        text = text,
        style = huge(BAND_FIGURE_SIZE.sp).copy(
            letterSpacing = (BAND_FIGURE_SIZE * NUMERAL_TRACKING).sp,
            brush = Brush.verticalGradient(listOf(ink.ink, ink.inkDeep)),
        ),
        maxLines = 1,
    )
}

/** The line under a band's label: what the figure is a share of. */
@Composable
private fun bandCaption() = MaterialTheme.typography.bodySmall.copy(
    fontSize = 12.5.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.W500,
)

/** One proportion of a whole, drawn as a track that is filled to it. */
@Composable
private fun ShareTrack(fraction: Float, ink: StoryInk, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(TRACK_HEIGHT)
            .clip(RoundedCornerShape(TRACK_HEIGHT / 2))
            .background(ink.faint),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0.015f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(TRACK_HEIGHT / 2))
                .background(Brush.horizontalGradient(listOf(ink.ink, ink.inkDeep))),
        )
    }
}

/** Several proportions of one whole, stepped down from the accent like the ring. */
@Composable
private fun StackedTrack(fractions: List<Float>, ink: StoryInk, modifier: Modifier = Modifier) {
    if (fractions.isEmpty()) return
    Row(
        modifier
            .fillMaxWidth()
            .height(TRACK_HEIGHT)
            .clip(RoundedCornerShape(TRACK_HEIGHT / 2))
            .background(ink.faint),
    ) {
        fractions.forEachIndexed { index, fraction ->
            Box(
                Modifier
                    .weight(fraction.coerceAtLeast(0.002f))
                    .fillMaxHeight()
                    .background(ink.segment(index)),
            )
        }
    }
}

/** One plays count against the biggest one, with its own figure at the end. */
@Composable
private fun PlaysBar(label: String, value: String, fraction: Float, ink: StoryInk) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = bandCaption(),
            color = ink.muted,
            maxLines = 1,
            modifier = Modifier.width(92.dp),
        )
        Box(Modifier.weight(1f)) { ShareTrack(fraction, ink) }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.sp,
            ),
            color = Color.White,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
private fun ColumnScope.Intro(summary: ReplaySummary, headline: List<HeadlineRun>) {
    Headline(headline)
    Spacer(Modifier.weight(1f))
    ArtworkCollage(summary)
    Spacer(Modifier.weight(1f))
    Text(
        text = stringResource(R.string.replay_private_counting),
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.5f),
    )
}

@Composable
private fun ColumnScope.Minutes(summary: ReplaySummary, headline: List<HeadlineRun>) {
    val context = LocalContext.current
    Headline(headline)
    Spacer(Modifier.weight(1f))
    ArtworkCollage(summary)
    Spacer(Modifier.weight(1f))
    Text(
        // "That's 0 hours" is what an unconditional hours line says for the
        // first afternoon of listening, and it reads as the page failing to
        // count rather than as a small number. Under an hour, the plays are the
        // only figure worth restating.
        text = buildString {
            if (summary.hours >= 1) {
                append(context.getString(R.string.replay_hours_across, grouped(summary.hours)))
            } else {
                append(context.getString(R.string.replay_across))
                append(" ")
            }
            // Add a comma+space separator between the hours and the track count
            if (summary.hours >= 1) {
                append(", ")
            }
            append(context.resources.getQuantityString(
                R.plurals.replay_play_count,
                summary.totalPlays,
                grouped(summary.totalPlays.toLong()),
            ))
            // Replace period+comma with just a comma
            if (summary.peakHour != null) {
                append(", mostly around ")
                append(formatHour(context, summary.peakHour!!))
                append(".")
            } else {
                append(".")
            }
        },
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.62f),
    )
}

/**
 * A number one with its runners-up.
 *
 * The same card for songs, artists and albums, because the shape of the fact is
 * identical in all three and only the noun changes. The ranked four underneath
 * are the part Apple's version leaves out and the reason this is worth opening
 * twice: the hero is the answer, the list is the evidence.
 */
@Composable
private fun ColumnScope.Leaderboard(
    summary: ReplaySummary,
    page: ReplayStoryPage,
    headline: List<HeadlineRun>,
    rows: List<ReplayRow>,
    circular: Boolean,
) {
    val context = LocalContext.current
    val ink = storyInk()
    val lead = rows.firstOrNull() ?: return
    val shape = if (circular) CircleShape else RoundedCornerShape(10.dp)
    Headline(headline)
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cover(lead.artworkUrl, lead.title, 100.dp, shape, HEADER_ART_PX, elevated = true)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = lead.title,
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.W800,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            lead.subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatListening(context, lead.ms)} · " + context.resources.getQuantityString(
                    R.plurals.replay_play_count,
                    lead.plays,
                    grouped(lead.plays.toLong()),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.55f),
            )
        }
    }
    Spacer(Modifier.weight(1f))
    // The band these three cards were missing: the hero at the top and the list
    // at the foot left the middle of the card empty, which read as a card that
    // had not finished loading. Each one answers a question its own rows cannot,
    // from the same minutes and plays they print.
    when (page) {
        ReplayStoryPage.ARTISTS -> ArtistShareBand(summary, ink)
        ReplayStoryPage.SONGS -> PlaysBand(summary, ink)
        ReplayStoryPage.ALBUMS -> AlbumShareBand(summary, ink)
        else -> Unit
    }
    Spacer(Modifier.weight(1f))
    rows.drop(1).forEach { row ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RankBadge(row.rank, AccentRed)
            Cover(row.artworkUrl, row.title, 36.dp, shape, ROW_ART_PX)
            Spacer(Modifier.width(12.dp))
            Text(
                text = row.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.W600,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatListening(context, row.ms),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun ColumnScope.Genres(summary: ReplaySummary, headline: List<HeadlineRun>) {
    val context = LocalContext.current
    val rows = summary.genreRows(STORY_ROWS)
    val lead = rows.firstOrNull() ?: return
    val ink = storyInk()
    Headline(headline)
    Spacer(Modifier.weight(0.5f))
    // What the card is about, in the band the file's own note calls the middle
    // one: how the genres divide the period, from the same minutes the rows
    // below print, so the ring can never disagree with them.
    val genreTotal = summary.genres.sumOf { it.ms }
    if (genreTotal > 0L) {
        StoryLabel(stringResource(R.string.replay_genre_mix), ink)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FocalGlow(ink, Modifier.size(RING_SIZE))
            GenreRing(rows, genreTotal, ink, Modifier.size(RING_SIZE))
        }
    }
    Spacer(Modifier.weight(1f))
    Hairline(ink.faint)
    Spacer(Modifier.height(18.dp))
    Text(
        text = lead.title,
        style = MaterialTheme.typography.displayLarge,
        fontSize = 60.sp,
        lineHeight = 62.sp,
        fontWeight = FontWeight.W800,
        color = Color.White,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = formatListening(context, lead.ms),
        style = MaterialTheme.typography.titleMedium,
        color = Color.White.copy(alpha = 0.6f),
    )
    Spacer(Modifier.height(22.dp))
    rows.drop(1).forEach { row ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RankBadge(row.rank, AccentRed)
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.W600,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatListening(context, row.ms),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.45f),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ColumnScope.Habits(summary: ReplaySummary, headline: List<HeadlineRun>) {
    val context = LocalContext.current
    val ink = storyInk()
    Headline(headline)
    Spacer(Modifier.weight(0.5f))
    // The summary keeps a bucket per hour of the day, so this curve is measured
    // rather than modelled: the shape is his, and the peak the dot sits on is
    // the same hour the foot of the card names.
    if (summary.hourOfDay.size >= 24 && summary.hourOfDay.any { it > 0L }) {
        StoryLabel(stringResource(R.string.replay_listening_by_hour), ink)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FocalGlow(ink, Modifier.fillMaxWidth().height(CURVE_HEIGHT))
            HourCurve(summary.hourOfDay, ink, Modifier.fillMaxWidth().height(CURVE_HEIGHT))
        }
    }
    Spacer(Modifier.weight(1f))
    if (summary.distinctAlbums > 0) {
        BigStat(grouped(summary.distinctAlbums.toLong()), stringResource(R.string.different_albums))
    }
    summary.busiestDay?.let {
        BigStat(
            formatDay(context, it),
            stringResource(R.string.your_biggest_day, formatListening(context, summary.busiestDayMs)),
        )
    }
    summary.peakHour?.let {
        BigStat(formatHour(context, it), stringResource(R.string.when_you_listen_the_most))
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun BigStat(value: String, label: String) {
    Column(Modifier.padding(bottom = 22.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.W800,
            color = Color.White,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.58f),
        )
    }
}

@Composable
private fun ColumnScope.Recap(summary: ReplaySummary, headline: List<HeadlineRun>) {
    val album = summary.albums.firstOrNull()
    val figure = grouped(summary.minutes)
    val ink = storyInk()
    Headline(headline)
    Spacer(Modifier.height(16.dp))
    // The band: the figure the card is named after, with the record it belongs
    // to beside it. The minutes are stated once, here, and the grid below is
    // the four answers that are not the number.
    Row(
        Modifier.fillMaxWidth().height(BAND_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            StoryLabel(stringResource(R.string.replay_minutes_listened), ink)
            Spacer(Modifier.height(4.dp))
            Text(
                text = figure,
                // Sized off the figure rather than left to clip: a lifetime of
                // listening is a longer number than a week's, and the card has
                // one line to hold it in.
                style = huge(figureSize(figure).sp).copy(
                    letterSpacing = (figureSize(figure) * NUMERAL_TRACKING).sp,
                    brush = Brush.verticalGradient(listOf(ink.ink, ink.inkDeep)),
                ),
                maxLines = 1,
            )
        }
        if (album != null) {
            Spacer(Modifier.width(18.dp))
            Cover(
                url = album.artworkUrl,
                fallbackText = album.title,
                size = COVER_SIZE,
                shape = RoundedCornerShape(14.dp),
                px = CARD_ART_PX,
            )
        }
    }
    Spacer(Modifier.height(24.dp))
    Hairline(ink.faint)
    val cells = mutableListOf<Pair<String, String>>()
    summary.songs.firstOrNull()?.let { cells += stringResource(R.string.top_song) to it.song.title }
    summary.artists.firstOrNull()?.let { cells += stringResource(R.string.top_artist) to it.title }
    album?.let { cells += stringResource(R.string.top_album) to it.title }
    summary.genres.firstOrNull()?.let {
        cells += stringResource(R.string.top_genre) to it.title.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) }
    }
    StatGrid(cells, ink)
    Spacer(Modifier.weight(1f))
    Text(
        text = stringResource(R.string.tap_share_for_picture),
        style = MaterialTheme.typography.bodyLarge,
        color = ink.muted,
    )
}

/**
 * The four answers that are not the number, as a page rather than a stack.
 *
 * Two columns with a hairline between them, because four facts of the same kind
 * are a table and a table is read, not scrolled past.
 */
@Composable
private fun StatGrid(rows: List<Pair<String, String>>, ink: StoryInk, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        rows.chunked(2).forEachIndexed { index, pair ->
            if (index > 0) Hairline(ink.faint)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                StatCell(pair[0], ink, Modifier.weight(1f))
                if (pair.size > 1) {
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(ink.faint))
                    StatCell(pair[1], ink, Modifier.weight(1f), start = 14.dp)
                }
            }
        }
    }
}

@Composable
private fun StatCell(row: Pair<String, String>, ink: StoryInk, modifier: Modifier = Modifier, start: Dp = 0.dp) {
    Column(modifier.padding(start = start, top = 26.dp, bottom = 26.dp)) {
        Text(
            text = row.first.uppercase(Locale.getDefault()),
            style = labelStyle(8.5.sp),
            color = ink.label,
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = row.second,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.W700,
                letterSpacing = 0.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Pieces ──────────────────────────────────────────────────────────────────

@Composable
internal fun Cover(
    url: String?,
    fallbackText: String,
    size: Dp,
    shape: Shape,
    px: Int,
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
) {
    val base = modifier
        .size(size)
        .let { if (elevated) it.shadow(18.dp, shape, clip = false) else it }
        .clip(shape)
    when {
        url != null -> AsyncImage(
            model = url.artworkAt(px),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = base,
        )
        fallbackText.isNotBlank() -> Box(base) { InitialTile(fallbackText, size, shape) }
        else -> Box(base.background(Color.White.copy(alpha = 0.10f)))
    }
}

/**
 * The scatter of covers and faces the opening cards are built around.
 *
 * Deliberately hand-placed rather than laid out. A grid of the top six looks
 * like a search result; the point of this is to look like a pile of records
 * someone has been through, which needs overlap, rotation and inconsistent
 * sizes — none of which any layout the framework offers will produce, and all of
 * which are stable here because the offsets are fractions of the box rather than
 * pixel positions.
 *
 * Artists come back as circles and releases as squares, which is the same
 * distinction every music app makes and the only label these need.
 */
@Composable
private fun ArtworkCollage(summary: ReplaySummary, modifier: Modifier = Modifier) {
    val covers = remember(summary) {
        summary.songs.mapNotNull { it.song.thumbnailUrl }.distinct().take(3)
    }
    val faces = remember(summary) {
        summary.artists.mapNotNull { it.artworkUrl }.distinct()
            .filterNot { it in covers }
            .take(3)
    }
    if (covers.isEmpty() && faces.isEmpty()) return

    BoxWithConstraints(modifier.fillMaxWidth().height(300.dp)) {
        val w = maxWidth
        val h = maxHeight
        // Top-left corner as a fraction of the box, then the size and the tilt.
        // Every anchor is chosen so `fraction * width + size` lands inside the
        // box on the narrowest frame this is drawn in — a piece cropped by the
        // edge reads as a layout that overflowed, not as a pile.
        val squares = listOf(
            Triple(0.26f to 0.34f, 168.dp, -3f),
            Triple(0.05f to 0.10f, 88.dp, -9f),
            Triple(0.62f to 0.04f, 72.dp, 7f),
        )
        val circles = listOf(
            Triple(0.02f to 0.62f, 62.dp, 0f),
            Triple(0.70f to 0.34f, 76.dp, 0f),
            Triple(0.44f to 0.78f, 66.dp, 0f),
        )
        covers.forEachIndexed { index, url ->
            val (position, size, angle) = squares[index]
            Cover(
                url = url,
                fallbackText = "",
                size = size,
                shape = RoundedCornerShape(4.dp),
                px = CARD_ART_PX,
                modifier = Modifier
                    .offset(x = w * position.first, y = h * position.second)
                    .rotate(angle),
                elevated = true,
            )
        }
        faces.forEachIndexed { index, url ->
            val (position, size, _) = circles[index]
            Cover(
                url = url,
                fallbackText = "",
                size = size,
                shape = CircleShape,
                px = CARD_ART_PX,
                modifier = Modifier.offset(x = w * position.first, y = h * position.second),
                elevated = true,
            )
        }
    }
}

/** [this] with every colour turned [degrees] around the wheel, tone untouched. */
internal fun MeshPalette.rotated(degrees: Float): MeshPalette {
    if (degrees == 0f) return this
    return MeshPalette(
        colors.map { color ->
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color.toArgb(), hsl)
            hsl[0] = (hsl[0] + degrees) % 360f
            Color(ColorUtils.HSLToColor(hsl))
        },
    )
}

/**
 * How much room [StoryChrome] takes above a card's content — the cross, the
 * segments and the two words, measured rather than guessed at because the
 * chrome is drawn over the pager and cannot push anything down.
 */
internal val CHROME_HEIGHT = 96.dp

/** How far down a chart a card goes. */
private const val STORY_ROWS = 5

/** The cards that carry a middle band, which share one backdrop and one ink. */
private val BAND_PAGES = setOf(ReplayStoryPage.GENRES, ReplayStoryPage.HABITS, ReplayStoryPage.SUMMARY)

/**
 * How far the figure's tracking closes, as a share of its own size, so the small
 * numeral in the ring and the huge one on the card tighten by the same amount
 * rather than by two numbers somebody picked.
 */
private const val NUMERAL_TRACKING = -0.04f

/**
 * The figure's own style, which the shared card figure and the band figures both
 * start from so a 34sp share and a 112sp minute count are the same face.
 */
private val Huge = TextStyle(fontWeight = FontWeight.W900, color = Color.White)

private fun huge(size: TextUnit) = Huge.copy(fontSize = size, lineHeight = size * 0.95f)

/** The figure's size, by how long the number is: a lifetime is longer than a week. */
private fun figureSize(figure: String): Float = when {
    figure.length <= 3 -> 112f
    figure.length == 4 -> 88f
    figure.length == 5 -> 72f
    figure.length == 6 -> 58f
    else -> 50f
}

/** The band the figure and its record sit in, and the record's own size. */
private val BAND_HEIGHT = 180.dp
private val COVER_SIZE = 124.dp

/** The genre ring, and the gap it leaves between segments. */
private val RING_SIZE = 158.dp
private const val RING_GAP = 2.4f

/** The height of the hour curve, ticks and peak label included. */
private val CURVE_HEIGHT = 150.dp

/** A band's figure, and the track a share is drawn on. */
private const val BAND_FIGURE_SIZE = 34f
private val TRACK_HEIGHT = 8.dp

/**
 * The shape of a story card, everywhere. See [StoryFrame] for why it is fixed
 * rather than following the screen.
 */
private const val STORY_ASPECT = 9f / 16f

/** How long a card holds before moving on, unless a finger is on the screen. */
private const val PAGE_MILLIS = 14_000f

/** The share of the width that means "back" — the left edge, as everywhere else. */
internal const val BACK_ZONE = 0.32f
