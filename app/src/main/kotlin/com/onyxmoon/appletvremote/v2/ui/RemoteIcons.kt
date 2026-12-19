package com.onyxmoon.appletvremote.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom zero-bloat Compose vector icon set for Onyx Remote v2 (replaces 42 MB material-icons-extended).
 */
object RemoteIcons {
    private fun vec(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    val Power: ImageVector by lazy {
        vec("Power") {
            path(fill = SolidColor(Color.White)) {
                moveTo(11f, 3f); horizontalLineTo(13f); verticalLineTo(12f); horizontalLineTo(11f); close()
                moveTo(16.95f, 5.64f); lineTo(15.54f, 7.05f)
                curveTo(17.1f, 8.61f, 18f, 10.7f, 18f, 13f)
                curveTo(18f, 16.31f, 15.31f, 19f, 12f, 19f)
                curveTo(8.69f, 19f, 6f, 16.31f, 6f, 13f)
                curveTo(6f, 10.7f, 6.9f, 8.61f, 8.46f, 7.05f)
                lineTo(7.05f, 5.64f)
                curveTo(5.12f, 7.56f, 4f, 10.15f, 4f, 13f)
                curveTo(4f, 17.42f, 7.58f, 21f, 12f, 21f)
                curveTo(16.42f, 21f, 20f, 17.42f, 20f, 13f)
                curveTo(20f, 10.15f, 18.88f, 7.56f, 16.95f, 5.64f); close()
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        vec("ChevronDown") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7.41f, 8.59f); lineTo(12f, 13.17f); lineTo(16.59f, 8.59f); lineTo(18f, 10f); lineTo(12f, 16f); lineTo(6f, 10f); close()
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        vec("ChevronUp") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7.41f, 15.41f); lineTo(12f, 10.83f); lineTo(16.59f, 15.41f); lineTo(18f, 14f); lineTo(12f, 8f); lineTo(6f, 14f); close()
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        vec("ChevronLeft") {
            path(fill = SolidColor(Color.White)) {
                moveTo(15.41f, 7.41f); lineTo(14f, 6f); lineTo(8f, 12f); lineTo(14f, 18f); lineTo(15.41f, 16.59f); lineTo(10.83f, 12f); close()
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        vec("ChevronRight") {
            path(fill = SolidColor(Color.White)) {
                moveTo(8.59f, 16.59f); lineTo(10f, 18f); lineTo(16f, 12f); lineTo(10f, 6f); lineTo(8.59f, 7.41f); lineTo(13.17f, 12f); close()
            }
        }
    }

    val Back: ImageVector by lazy {
        vec("Back") {
            path(fill = SolidColor(Color.White)) {
                moveTo(20f, 11f); horizontalLineTo(7.83f); lineTo(13.42f, 5.41f); lineTo(12f, 4f); lineTo(4f, 12f); lineTo(12f, 20f); lineTo(13.41f, 18.59f); lineTo(7.83f, 13f); horizontalLineTo(20f); close()
            }
        }
    }

    val Tv: ImageVector by lazy {
        vec("Tv") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(3f, 5f); horizontalLineTo(21f); verticalLineTo(17f); horizontalLineTo(3f); close()
                moveTo(5f, 7f); verticalLineTo(15f); horizontalLineTo(19f); verticalLineTo(7f); close()
                moveTo(8f, 19f); horizontalLineTo(16f); verticalLineTo(21f); horizontalLineTo(8f); close()
            }
        }
    }

    val PlayPause: ImageVector by lazy {
        vec("PlayPause") {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 6f); lineTo(12f, 12f); lineTo(4f, 18f); close()
                moveTo(14f, 6f); horizontalLineTo(16.5f); verticalLineTo(18f); horizontalLineTo(14f); close()
                moveTo(18.5f, 6f); horizontalLineTo(21f); verticalLineTo(18f); horizontalLineTo(18.5f); close()
            }
        }
    }

    val Rewind: ImageVector by lazy {
        vec("Rewind") {
            path(fill = SolidColor(Color.White)) {
                moveTo(11f, 18f); verticalLineTo(6f); lineTo(2.5f, 12f); close()
                moveTo(20f, 18f); verticalLineTo(6f); lineTo(11.5f, 12f); close()
            }
        }
    }

    val Forward: ImageVector by lazy {
        vec("Forward") {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 18f); lineTo(12.5f, 12f); lineTo(4f, 6f); close()
                moveTo(13f, 18f); lineTo(21.5f, 12f); lineTo(13f, 6f); close()
            }
        }
    }

    val Mute: ImageVector by lazy {
        vec("Mute") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f); verticalLineTo(15f); horizontalLineTo(7f); lineTo(12f, 20f); verticalLineTo(4f); lineTo(7f, 9f); close()
                moveTo(16.5f, 12f); lineTo(19.5f, 9f); lineTo(18.09f, 7.59f); lineTo(15.09f, 10.59f); lineTo(12.09f, 7.59f); close()
                moveTo(19.5f, 15f); lineTo(16.5f, 12f); lineTo(15.09f, 13.41f); lineTo(18.09f, 16.41f); close()
            }
        }
    }

    val VolDown: ImageVector by lazy {
        vec("VolDown") {
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 9f); verticalLineTo(15f); horizontalLineTo(9f); lineTo(14f, 20f); verticalLineTo(4f); lineTo(9f, 9f); close()
                moveTo(16f, 11f); horizontalLineTo(21f); verticalLineTo(13f); horizontalLineTo(16f); close()
            }
        }
    }

    val VolUp: ImageVector by lazy {
        vec("VolUp") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f); verticalLineTo(15f); horizontalLineTo(7f); lineTo(12f, 20f); verticalLineTo(4f); lineTo(7f, 9f); close()
                moveTo(17f, 9f); horizontalLineTo(19f); verticalLineTo(11f); horizontalLineTo(21f); verticalLineTo(13f); horizontalLineTo(19f); verticalLineTo(15f); horizontalLineTo(17f); verticalLineTo(13f); horizontalLineTo(15f); verticalLineTo(11f); horizontalLineTo(17f); close()
            }
        }
    }

    val Mic: ImageVector by lazy {
        vec("Mic") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 14f)
                curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
                verticalLineTo(5f)
                curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
                curveTo(10.34f, 2f, 9f, 3.34f, 9f, 5f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f); close()
                moveTo(17f, 11f)
                curveTo(17f, 13.76f, 14.76f, 16f, 12f, 16f)
                curveTo(9.24f, 16f, 7f, 13.76f, 7f, 11f)
                horizontalLineTo(5f)
                curveTo(5f, 14.53f, 7.61f, 17.43f, 11f, 17.92f)
                verticalLineTo(21f); horizontalLineTo(13f); verticalLineTo(17.92f)
                curveTo(16.39f, 17.43f, 19f, 14.53f, 19f, 11f); close()
            }
        }
    }

    val Keyboard: ImageVector by lazy {
        vec("Keyboard") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(2f, 5f); horizontalLineTo(22f); verticalLineTo(19f); horizontalLineTo(2f); close()
                moveTo(4f, 7f); verticalLineTo(17f); horizontalLineTo(20f); verticalLineTo(7f); close()
                moveTo(6f, 9f); horizontalLineTo(8f); verticalLineTo(11f); horizontalLineTo(6f); close()
                moveTo(10f, 9f); horizontalLineTo(12f); verticalLineTo(11f); horizontalLineTo(10f); close()
                moveTo(14f, 9f); horizontalLineTo(16f); verticalLineTo(11f); horizontalLineTo(14f); close()
                moveTo(7f, 13f); horizontalLineTo(17f); verticalLineTo(15f); horizontalLineTo(7f); close()
            }
        }
    }

    val Captions: ImageVector by lazy {
        vec("Captions") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 6f); horizontalLineTo(21f); verticalLineTo(18f); horizontalLineTo(3f); close()
                moveTo(10f, 10f); horizontalLineTo(7f); verticalLineTo(14f); horizontalLineTo(10f)
                moveTo(17f, 10f); horizontalLineTo(14f); verticalLineTo(14f); horizontalLineTo(17f)
            }
        }
    }

    val Apps: ImageVector by lazy {
        vec("Apps") {
            path(fill = SolidColor(Color.White)) {
                for (r in listOf(4f, 10f, 16f)) {
                    for (c in listOf(4f, 10f, 16f)) {
                        moveTo(c, r); horizontalLineTo(c + 4f); verticalLineTo(r + 4f); horizontalLineTo(c); close()
                    }
                }
            }
        }
    }

    val LiveTv: ImageVector by lazy {
        vec("LiveTv") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(8f, 3f); lineTo(12f, 7f); lineTo(16f, 3f); lineTo(17.4f, 4.4f); lineTo(14.8f, 7f); horizontalLineTo(21f); verticalLineTo(19f); horizontalLineTo(3f); verticalLineTo(7f); horizontalLineTo(9.2f); lineTo(6.6f, 4.4f); close()
                moveTo(5f, 9f); verticalLineTo(17f); horizontalLineTo(19f); verticalLineTo(9f); close()
                moveTo(10f, 10.5f); lineTo(15f, 13f); lineTo(10f, 15.5f); close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        vec("Refresh") {
            path(fill = SolidColor(Color.White)) {
                moveTo(17.65f, 6.35f)
                curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
                curveTo(7.58f, 4f, 4.01f, 7.58f, 4.01f, 12f)
                curveTo(4.01f, 16.42f, 7.58f, 20f, 12f, 20f)
                curveTo(15.73f, 20f, 18.84f, 17.45f, 19.73f, 14f)
                horizontalLineTo(17.65f)
                curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                curveTo(13.66f, 6f, 15.14f, 6.69f, 16.22f, 7.78f)
                lineTo(13f, 11f); horizontalLineTo(20f); verticalLineTo(4f); close()
            }
        }
    }

    val Plus: ImageVector by lazy {
        vec("Plus") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 13f); horizontalLineTo(13f); verticalLineTo(19f); horizontalLineTo(11f); verticalLineTo(13f); horizontalLineTo(5f); verticalLineTo(11f); horizontalLineTo(11f); verticalLineTo(5f); horizontalLineTo(13f); verticalLineTo(11f); horizontalLineTo(19f); close()
            }
        }
    }
}
