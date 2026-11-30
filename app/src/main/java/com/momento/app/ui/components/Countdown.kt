package com.momento.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.momento.app.R
import com.momento.app.domain.CountdownLabel
import com.momento.app.domain.RemainingTime
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

/**
 * Counts down to [target] on its own timer, so each row updates without the whole screen redrawing.
 * Seconds show under an hour, hours and minutes under a day, and days and hours after that.
 * Once the moment has passed it shows "Now" and stops ticking.
 */
@Composable
fun CountdownText(
    target: Instant,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodySmall,
    color: Color = MaterialTheme.colorScheme.primary,
    fontWeight: FontWeight? = null,
) {
    val label by produceState(initialValue = RemainingTime.labelFor(Duration.between(Instant.now(), target)), target) {
        while (true) {
            val remaining = Duration.between(Instant.now(), target)
            value = RemainingTime.labelFor(remaining)
            if (remaining.isNegative || remaining.isZero) awaitCancellation()
            delay(RemainingTime.refreshMillis(remaining))
        }
    }
    Text(
        text = countdownLabelText(label),
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
    )
}

@Composable
private fun countdownLabelText(label: CountdownLabel): String = when (label) {
    CountdownLabel.Now -> stringResource(R.string.countdown_now)
    is CountdownLabel.Clock -> "%02d:%02d".format(label.minutes, label.seconds)
    is CountdownLabel.HoursMinutes -> stringResource(R.string.countdown_hm, label.hours, label.minutes)
    is CountdownLabel.DaysHours -> stringResource(R.string.countdown_dh, label.days, label.hours)
}
