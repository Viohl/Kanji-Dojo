package ua.syt0r.kanji.presentation.common.ui.kanji

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext

/**
 * Android's "remove animations" setting sets the animator duration scale to 0, which makes
 * every Compose animation finish at once. Stroke animations are content (they show how a letter
 * is written, and the writing practice relies on them), not decoration, so they always run at
 * normal speed.
 */
private object NormalSpeedMotionScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

suspend fun <T> withNormalSpeedAnimations(block: suspend CoroutineScope.() -> T): T =
    withContext(NormalSpeedMotionScale, block)

@Composable
fun StrokeAnimationEffect(key: Any?, block: suspend CoroutineScope.() -> Unit) {
    LaunchedEffect(key) { withNormalSpeedAnimations(block) }
}
