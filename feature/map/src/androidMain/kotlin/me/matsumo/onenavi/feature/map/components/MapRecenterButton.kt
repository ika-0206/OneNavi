package me.matsumo.onenavi.feature.map.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.matsumo.onenavi.core.navigation.newguidance.model.GpsSignalState
import me.matsumo.onenavi.core.navigation.newguidance.model.VehiclePositionSource
import me.matsumo.onenavi.core.resource.Res
import me.matsumo.onenavi.core.resource.home_map_control_recenter
import me.matsumo.onenavi.core.resource.home_map_navigation_gps_lost
import me.matsumo.onenavi.core.resource.home_map_navigation_gps_lost_dead_reckoning
import org.jetbrains.compose.resources.stringResource

/**
 * 地図領域の下部に出す現在地復帰コントロール。
 *
 * 測位低下中は状態カードを表示し、自車追従が外れている間だけ現在地復帰ボタンをフェードで出す。
 * ボタンタップで自車追従（案内中は案内カメラ）へ復帰する。
 *
 * @param isVisible 現在地復帰ボタンを表示するか。自車追従中は false
 * @param bottomPadding 下部の障害物（ボトムシート / 案内カード / ナビバー）を避ける下 padding
 * @param gpsSignalState 案内で使う測位信号の状態
 * @param positionSource 現在の案内位置が実測値か推定値かを表す種別。非案内中は null
 * @param onClicked ボタン押下時の処理
 */
@Composable
internal fun MapRecenterButton(
    isVisible: Boolean,
    bottomPadding: Dp,
    gpsSignalState: GpsSignalState,
    positionSource: VehiclePositionSource?,
    onClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding)
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapRecenterGpsSignalCard(
                gpsSignalState = gpsSignalState,
                positionSource = positionSource,
            )

            AnimatedVisibility(
                visible = isVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Button(onClicked) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                        )

                        Text(
                            text = stringResource(Res.string.home_map_control_recenter),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapRecenterGpsSignalCard(
    gpsSignalState: GpsSignalState,
    positionSource: VehiclePositionSource?,
    modifier: Modifier = Modifier,
) {
    val lost = gpsSignalState as? GpsSignalState.Lost ?: return
    val elapsedSeconds = lost.elapsedSeconds.toInt().coerceAtLeast(0)
    val isDeadReckoning = positionSource == VehiclePositionSource.DEAD_RECKONING
    val text = if (isDeadReckoning) {
        stringResource(Res.string.home_map_navigation_gps_lost_dead_reckoning, elapsedSeconds)
    } else {
        stringResource(Res.string.home_map_navigation_gps_lost, elapsedSeconds)
    }

    Surface(
        modifier = modifier.shadow(
            elevation = 6.dp,
            shape = GpsSignalCardShape,
        ),
        shape = GpsSignalCardShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 測位低下カードの角丸形状。 */
private val GpsSignalCardShape = RoundedCornerShape(12.dp)
