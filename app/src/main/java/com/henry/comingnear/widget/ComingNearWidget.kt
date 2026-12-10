package com.henry.comingnear.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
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
import com.henry.comingnear.data.local.createAppPreferences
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
import kotlinx.coroutines.flow.first

class ComingNearWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(110.dp, 110.dp)
        private val EXPANDED_SIZE = DpSize(250.dp, 110.dp)

        val KEY_DISTANCE_METERS = doublePreferencesKey("widget_distance_meters")
        val KEY_REFRESHED_FEEDBACK = booleanPreferencesKey("widget_refreshed_feedback")
        val KEY_REVISION = intPreferencesKey("widget_revision")
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, EXPANDED_SIZE),
    )

    private val widgetColorProviders = ColorProviders(
        light = ComingNearLightColorScheme,
        dark = ComingNearDarkColorScheme,
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appPreferences = createAppPreferences(context.applicationContext)
        val initialTracking = appPreferences.trackingEnabledFlow.first()
        val initialTarget = appPreferences.targetLocationFlow.first()

        provideContent {
            val trackingEnabled by appPreferences.trackingEnabledFlow.collectAsState(initial = initialTracking)
            val targetLocation by appPreferences.targetLocationFlow.collectAsState(initial = initialTarget)
            val prefs = currentState<Preferences>()

            // Reading revision ensures Glance recomposes when external updates push a bump.
            @Suppress("UNUSED_VARIABLE")
            val revision = prefs[KEY_REVISION] ?: 0
            val distanceMeters = prefs[KEY_DISTANCE_METERS]?.takeIf { it >= 0.0 }
            val refreshedFeedback = prefs[KEY_REFRESHED_FEEDBACK] ?: false

            val uiState = buildWidgetUiState(
                trackingEnabled = trackingEnabled,
                targetLocation = targetLocation,
                distanceMeters = distanceMeters,
                refreshedFeedback = refreshedFeedback,
            )

            GlanceTheme(colors = widgetColorProviders) {
                val size = LocalSize.current
                if (size.width >= 220.dp) {
                    ExpandedWidgetContent(uiState)
                } else {
                    CompactWidgetContent(uiState)
                }
            }
        }
    }
}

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
private fun ExpandedWidgetContent(state: WidgetUiState) {
    val pillBg = if (state.isTracking) WidgetColors.successContainer else WidgetColors.surfaceContainerHigh
    val pillTextColor = if (state.isTracking) WidgetColors.onSuccessContainer else GlanceTheme.colors.onSurfaceVariant
    val dotColor = if (state.isTracking) WidgetColors.success else WidgetColors.neutralDot

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.surfaceContainerLowest)
            .cornerRadius(24.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        // Header row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(WidgetColors.surfaceContainer)
                    .cornerRadius(13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_favorite),
                    contentDescription = null,
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Text(
                text = "Coming Near",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )

            Spacer(modifier = GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier
                    .background(pillBg)
                    .cornerRadius(99.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(7.dp)
                        .background(dotColor)
                        .cornerRadius(4.dp),
                ) {}
                Spacer(modifier = GlanceModifier.width(5.dp))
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

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Distance & target row (tap opens MainActivity)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(WidgetColors.surfaceContainerLow)
                .cornerRadius(16.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = state.distanceText,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = state.subtitleText,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
            }

            Box(
                modifier = GlanceModifier
                    .size(40.dp)
                    .background(WidgetColors.surfaceContainerLowest)
                    .cornerRadius(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_location_on),
                    contentDescription = null,
                    modifier = GlanceModifier.size(20.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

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
                    .cornerRadius(14.dp)
                    .clickable(actionRunCallback<ToggleTrackingAction>())
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(toggleIcon),
                    contentDescription = null,
                    modifier = GlanceModifier.size(16.dp),
                    colorFilter = ColorFilter.tint(toggleFg),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = state.toggleButtonText,
                    style = TextStyle(
                        color = toggleFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Row(
                modifier = GlanceModifier
                    .background(WidgetColors.surfaceContainerHigh)
                    .cornerRadius(14.dp)
                    .clickable(actionRunCallback<RefreshDistanceAction>())
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = null,
                    modifier = GlanceModifier.size(16.dp),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = state.refreshButtonText,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun CompactWidgetContent(state: WidgetUiState) {
    val dotColor = if (state.isTracking) WidgetColors.success else WidgetColors.neutralDot
    val pillBg = if (state.isTracking) WidgetColors.successContainer else WidgetColors.surfaceContainerHigh
    val pillFg = if (state.isTracking) WidgetColors.onSuccessContainer else GlanceTheme.colors.onSurfaceVariant

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.surfaceContainerLowest)
            .cornerRadius(24.dp)
            .clickable(actionRunCallback<ToggleTrackingAction>())
            .padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(14.dp),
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
                    .size(10.dp)
                    .background(dotColor)
                    .cornerRadius(5.dp),
            ) {}
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        Text(
            text = state.distanceText,
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = "Vị trí bạn gái",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
            ),
            maxLines = 1,
        )

        Spacer(modifier = GlanceModifier.defaultWeight())

        Box(
            modifier = GlanceModifier
                .background(pillBg)
                .cornerRadius(99.dp)
                .padding(horizontal = 10.dp, vertical = 4.dp),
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
