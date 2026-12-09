package cat.ruteta.phone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp



@Composable
fun RunnerIcon(tint: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
fun WalkerIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Cabeza
        drawCircle(
            color = tint,
            radius = w * 0.12f,
            center = Offset(w * 0.50f, h * 0.18f),
        )

        // Torso erguido
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.28f),
            end = Offset(w * 0.48f, h * 0.54f),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Brazo delantero (caminando suave)
        val frontArm = Path().apply {
            moveTo(w * 0.50f, h * 0.32f)
            lineTo(w * 0.65f, h * 0.42f)
            lineTo(w * 0.60f, h * 0.52f)
        }
        drawPath(
            path = frontArm,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Brazo trasero
        val backArm = Path().apply {
            moveTo(w * 0.50f, h * 0.32f)
            lineTo(w * 0.35f, h * 0.42f)
            lineTo(w * 0.40f, h * 0.52f)
        }
        drawPath(
            path = backArm,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Pierna delantera
        val frontLeg = Path().apply {
            moveTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.62f, h * 0.72f)
            lineTo(w * 0.66f, h * 0.88f)
        }
        drawPath(
            path = frontLeg,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Pierna trasera
        val backLeg = Path().apply {
            moveTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.34f, h * 0.72f)
            lineTo(w * 0.28f, h * 0.88f)
        }
        drawPath(
            path = backLeg,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun HikerIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Cabeza
        drawCircle(
            color = tint,
            radius = w * 0.11f,
            center = Offset(w * 0.48f, h * 0.18f),
        )

        // Mochila
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.20f, h * 0.30f),
            size = Size(w * 0.18f, h * 0.26f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )

        // Torso
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.28f),
            end = Offset(w * 0.42f, h * 0.55f),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Brazo sosteniendo bastón
        val arm = Path().apply {
            moveTo(w * 0.45f, h * 0.32f)
            lineTo(w * 0.62f, h * 0.44f)
            lineTo(w * 0.72f, h * 0.48f)
        }
        drawPath(
            path = arm,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Bastón de senderismo
        drawLine(
            color = tint,
            start = Offset(w * 0.72f, h * 0.25f),
            end = Offset(w * 0.78f, h * 0.90f),
            strokeWidth = 2.0.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Pierna delantera
        val frontLeg = Path().apply {
            moveTo(w * 0.42f, h * 0.55f)
            lineTo(w * 0.58f, h * 0.72f)
            lineTo(w * 0.64f, h * 0.90f)
        }
        drawPath(
            path = frontLeg,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Pierna trasera
        val backLeg = Path().apply {
            moveTo(w * 0.42f, h * 0.55f)
            lineTo(w * 0.30f, h * 0.72f)
            lineTo(w * 0.24f, h * 0.90f)
        }
        drawPath(
            path = backLeg,
            color = tint,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
