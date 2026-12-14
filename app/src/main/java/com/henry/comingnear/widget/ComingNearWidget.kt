package com.henry.comingnear.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.henry.comingnear.MainActivity
import com.henry.comingnear.R
import com.henry.comingnear.ui.theme.ComingNearDarkColorScheme
import com.henry.comingnear.ui.theme.ComingNearLightColorScheme
import com.henry.comingnear.ui.theme.DarkOutline
import com.henry.comingnear.ui.theme.DarkSurfaceContainer
import com.henry.comingnear.ui.theme.DarkSurfaceContainerHigh
import com.henry.comingnear.ui.theme.DarkSurfaceContainerLow
import com.henry.comingnear.ui.theme.DarkSurfaceContainerLowest
import com.henry.comingnear.ui.theme.LightOutline
import com.henry.comingnear.ui.theme.LightSurfaceContainer
import com.henry.comingnear.ui.theme.LightSurfaceContainerHigh
import com.henry.comingnear.ui.theme.LightSurfaceContainerLow
import com.henry.comingnear.ui.theme.LightSurfaceContainerLowest
import com.henry.comingnear.ui.theme.OnSuccessContainerDark
import com.henry.comingnear.ui.theme.OnSuccessContainerLight
import com.henry.comingnear.ui.theme.SuccessContainerDark
import com.henry.comingnear.ui.theme.SuccessContainerLight
import com.henry.comingnear.ui.theme.SuccessDark
import com.henry.comingnear.ui.theme.SuccessLight

private val ComingNearWidgetColorProviders = ColorProviders(
    light = ComingNearLightColorScheme,
    dark = ComingNearDarkColorScheme,
)

private object WidgetColors {
    val surfaceContainerLowest = ColorProvider(day = LightSurfaceContainerLowest, night = DarkSurfaceContainerLowest)
    val surfaceContainerLow = ColorProvider(day = LightSurfaceContainerLow, night = DarkSurfaceContainerLow)
    val surfaceContainer = ColorProvider(day = LightSurfaceContainer, night = DarkSurfaceContainer)
    val surfaceContainerHigh = ColorProvider(day = LightSurfaceContainerHigh, night = DarkSurfaceContainerHigh)
    val success = ColorProvider(day = SuccessLight, night = SuccessDark)
    val successContainer = ColorProvider(day = SuccessContainerLight, night = SuccessContainerDark)
    val onSuccessContainer = ColorProvider(day = OnSuccessContainerLight, night = OnSuccessContainerDark)
    val neutralDot = ColorProvider(day = LightOutline, night = DarkOutline)
}

@Composable
internal fun ComingNearWidgetContent(
    context: Context,
    state: WidgetUiState,
    isExpanded: Boolean,
) {
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val toggleIntent = Intent(context, ComingNearWidgetActionReceiver::class.java).apply {
        action = ComingNearWidgetActionReceiver.ACTION_TOGGLE_TRACKING
    }
    val refreshIntent = Intent(context, ComingNearWidgetActionReceiver::class.java).apply {
        action = ComingNearWidgetActionReceiver.ACTION_REFRESH_DISTANCE
    }

    GlanceTheme(colors = ComingNearWidgetColorProviders) {
        if (isExpanded) {
            ExpandedWidgetContent(
                state = state,
                openAppIntent = openAppIntent,
                toggleIntent = toggleIntent,
                refreshIntent = refreshIntent,
            )
        } else {
            CompactWidgetContent(
                state = state,
                toggleIntent = toggleIntent,
            )
        }
    }
}

@Composable
private fun ExpandedWidgetContent(
    state: WidgetUiState,
    openAppIntent: Intent,
    toggleIntent: Intent,
    refreshIntent: Intent,
) {
    val pillBg = if (state.isTracking) WidgetColors.successContainer else WidgetColors.surfaceContainerHigh
    val pillTextColor = if (state.isTracking) WidgetColors.onSuccessContainer else GlanceTheme.colors.onSurfaceVariant
    val dotColor = if (state.isTracking) WidgetColors.success else WidgetColors.neutralDot

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.surfaceContainerLowest)
            .cornerRadius(22.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        // Header row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .background(WidgetColors.surfaceContainer)
                    .cornerRadius(11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_favorite),
                    contentDescription = null,
                    modifier = GlanceModifier.size(12.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Text(
                text = "Coming Near",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )

            Spacer(modifier = GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier
                    .background(pillBg)
                    .cornerRadius(99.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(6.dp)
                        .background(dotColor)
                        .cornerRadius(3.dp),
                ) {}
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = state.statusPillText,
                    style = TextStyle(
                        color = pillTextColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Distance & target row (tap opens MainActivity)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(WidgetColors.surfaceContainerLow)
                .cornerRadius(14.dp)
                .clickable(actionStartActivity(openAppIntent))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = state.distanceText,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = state.subtitleText,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }

            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .background(WidgetColors.surfaceContainerLowest)
                    .cornerRadius(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_location_on),
                    contentDescription = null,
                    modifier = GlanceModifier.size(16.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Quick action buttons
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            val toggleBg = if (state.isTracking) GlanceTheme.colors.primary else WidgetColors.surfaceContainerHigh
            val toggleFg = if (state.isTracking) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurface
            val toggleIcon = if (state.isTracking) R.drawable.ic_widget_pause else R.drawable.ic_widget_play_arrow

            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(toggleBg)
                    .cornerRadius(12.dp)
                    .clickable(actionSendBroadcast(toggleIntent))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(toggleIcon),
                    contentDescription = null,
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(toggleFg),
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                Text(
                    text = state.toggleButtonText,
                    style = TextStyle(
                        color = toggleFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Row(
                modifier = GlanceModifier
                    .background(WidgetColors.surfaceContainerHigh)
                    .cornerRadius(12.dp)
                    .clickable(actionSendBroadcast(refreshIntent))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = null,
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = state.refreshButtonText,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun CompactWidgetContent(
    state: WidgetUiState,
    toggleIntent: Intent,
) {
    val dotColor = if (state.isTracking) WidgetColors.success else WidgetColors.neutralDot
    val pillBg = if (state.isTracking) WidgetColors.successContainer else WidgetColors.surfaceContainerHigh
    val pillFg = if (state.isTracking) WidgetColors.onSuccessContainer else GlanceTheme.colors.onSurfaceVariant

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.surfaceContainerLowest)
            .cornerRadius(24.dp)
            .clickable(actionSendBroadcast(toggleIntent))
            .padding(12.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_favorite),
                    contentDescription = null,
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                )
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            Box(
                modifier = GlanceModifier
                    .size(9.dp)
                    .background(dotColor)
                    .cornerRadius(5.dp),
            ) {}
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        Text(
            text = state.distanceText,
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = "Vị trí bạn gái",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 11.sp,
            ),
            maxLines = 1,
        )

        Spacer(modifier = GlanceModifier.defaultWeight())

        Box(
            modifier = GlanceModifier
                .background(pillBg)
                .cornerRadius(99.dp)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text = state.compactStatusText,
                style = TextStyle(
                    color = pillFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
