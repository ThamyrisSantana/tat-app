package br.vendas.app.ui.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** The years the calendar offers, as Material's date picker did before (1900 to 2100). */
val CALENDAR_YEARS = 1900..2100

private val CalendarShape = RoundedCornerShape(24.dp)

/** How far a finger must slide sideways over the days to turn the month. */
private const val SWIPE_THRESHOLD_PX = 80f

/**
 * One month on a light grey card, after the owner's design of 2026-12-15: the month name between
 * two round white arrows, the weekdays in grey ("dom seg ter…", the week starting on the
 * language's first day), and the days, the [selected] one in a violet circle and today circled in
 * violet. Sliding sideways over the days turns the month; tapping the month name lists the
 * [years] to jump to another one (as Material's picker did). [monthTitle] and [dayDescription]
 * ("Terça, 15 de dezembro de 2026", read by TalkBack for each day) come from the app's formatting.
 */
@Composable
fun MonthCalendar(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    today: LocalDate,
    monthTitle: (YearMonth) -> String,
    dayDescription: (LocalDate) -> String,
    modifier: Modifier = Modifier,
    years: IntRange = CALENDAR_YEARS,
) {
    val colors = AppTheme.colors
    var pickingYear by rememberSaveable { mutableStateOf(false) }
    val first = YearMonth.of(years.first, 1)
    val last = YearMonth.of(years.last, 12)
    Column(
        modifier
            .fillMaxWidth()
            .clip(CalendarShape)
            .background(colors.sunken)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (pickingYear) {
                Spacer(Modifier.width(48.dp))
            } else {
                RoundArrow(AppIcons.ChevronLeft, stringResource(R.string.calendar_previous_month), enabled = month > first) {
                    onMonthChange(month.minusMonths(1))
                }
            }
            MonthTitle(
                text = monthTitle(month),
                pickingYear = pickingYear,
                onToggle = { pickingYear = !pickingYear },
                modifier = Modifier.weight(1f),
            )
            if (pickingYear) {
                Spacer(Modifier.width(48.dp))
            } else {
                RoundArrow(AppIcons.ChevronRight, stringResource(R.string.calendar_next_month), enabled = month < last) {
                    onMonthChange(month.plusMonths(1))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (pickingYear) {
            YearGrid(
                years = years,
                current = month.year,
                thisYear = today.year,
                onPick = {
                    onMonthChange(month.withYear(it))
                    pickingYear = false
                },
            )
        } else {
            val canGoBack by rememberUpdatedState(month > first)
            val canGoOn by rememberUpdatedState(month < last)
            val turn by rememberUpdatedState(onMonthChange)
            val shown by rememberUpdatedState(month)
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn())
                        .togetherWith(slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
                },
                label = "calendarMonth",
                modifier = Modifier.pointerInput(Unit) {
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = {
                            when {
                                dragged < -SWIPE_THRESHOLD_PX && canGoOn -> turn(shown.plusMonths(1))
                                dragged > SWIPE_THRESHOLD_PX && canGoBack -> turn(shown.minusMonths(1))
                            }
                        },
                        onHorizontalDrag = { _, amount -> dragged += amount },
                    )
                },
            ) { shownMonth ->
                DaysGrid(shownMonth, selected, today, onSelect, dayDescription)
            }
        }
    }
}

/** The month name; a tap switches to the list of years and back, a small arrow shows which way. */
@Composable
private fun MonthTitle(text: String, pickingYear: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val action = stringResource(if (pickingYear) R.string.calendar_back_to_days else R.string.calendar_pick_year)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = AppTheme.type.screenTitle.copy(fontSize = 16.sp, lineHeight = 22.sp),
            color = AppTheme.colors.ink,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            if (pickingYear) AppIcons.ChevronUp else AppIcons.ChevronDown,
            contentDescription = null,
            tint = AppTheme.colors.muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** A month arrow: a 40dp white circle with a light border, in a 48dp touch target. */
@Composable
private fun RoundArrow(icon: ImageVector, contentDescription: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.card)
                .border(1.dp, colors.fieldBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.ink else colors.faint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DaysGrid(
    month: YearMonth,
    selected: LocalDate?,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    dayDescription: (LocalDate) -> String,
) {
    val locale = LocalLocale.current.platformLocale
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val weekdays = (0 until DAYS_IN_WEEK).map { firstDay.plus(it.toLong()) }
    val leadingBlanks = (month.atDay(1).dayOfWeek.value - firstDay.value + DAYS_IN_WEEK) % DAYS_IN_WEEK
    val cells = leadingBlanks + month.lengthOfMonth()
    val todayText = stringResource(R.string.calendar_today)
    Column(Modifier.fillMaxWidth()) {
        // The weekday names are read with each day, so TalkBack skips this row.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            weekdays.forEach { day ->
                Text(
                    day.shortName(locale),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = AppTheme.colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                )
            }
        }
        for (week in 0 until (cells + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK) {
            Row(Modifier.fillMaxWidth()) {
                for (column in 0 until DAYS_IN_WEEK) {
                    val dayNumber = week * DAYS_IN_WEEK + column - leadingBlanks + 1
                    if (dayNumber in 1..month.lengthOfMonth()) {
                        val date = month.atDay(dayNumber)
                        val description = dayDescription(date).let { if (date == today) "$it, $todayText" else it }
                        DayCell(date, isSelected = date == selected, isToday = date == today, description, onSelect, Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.weight(1f).height(DAY_HEIGHT))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    description: String,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Box(
        modifier
            .height(DAY_HEIGHT)
            .selectable(selected = isSelected, role = Role.Button) { onSelect(date) }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (isSelected) colors.inverseCard else colors.sunken)
                .then(if (isToday && !isSelected) Modifier.border(1.5.dp, colors.inverseCard, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                color = when {
                    isSelected -> colors.onInverseCard
                    isToday -> colors.inverseCard
                    else -> colors.ink
                },
            )
        }
    }
}

/** The years in three columns, opened on the one shown; this year is circled like today. */
@Composable
private fun YearGrid(years: IntRange, current: Int, thisYear: Int, onPick: (Int) -> Unit) {
    val colors = AppTheme.colors
    val state = rememberLazyGridState(initialFirstVisibleItemIndex = ((current - years.first) - YEAR_COLUMNS * 2).coerceAtLeast(0))
    LazyVerticalGrid(
        columns = GridCells.Fixed(YEAR_COLUMNS),
        state = state,
        modifier = Modifier.fillMaxWidth().height(YEAR_GRID_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(years.toList(), key = { it }) { year ->
            val isCurrent = year == current
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(PillShape)
                    .background(if (isCurrent) colors.inverseCard else colors.sunken)
                    .then(if (year == thisYear && !isCurrent) Modifier.border(1.5.dp, colors.inverseCard, PillShape) else Modifier)
                    .selectable(selected = isCurrent, role = Role.Button) { onPick(year) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    year.toString(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium),
                    color = if (isCurrent) colors.onInverseCard else colors.ink,
                )
            }
        }
    }
}

/** "dom", "seg"… / "Sun", "Mon"…, without the dot some languages add. */
private fun DayOfWeek.shortName(locale: Locale): String = getDisplayName(TextStyle.SHORT, locale).removeSuffix(".")

private const val DAYS_IN_WEEK = 7
private const val YEAR_COLUMNS = 3
private val DAY_HEIGHT = 48.dp
private val YEAR_GRID_HEIGHT = 290.dp
