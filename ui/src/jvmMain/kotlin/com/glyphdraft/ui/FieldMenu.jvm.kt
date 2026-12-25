package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLocalization
import androidx.compose.ui.platform.PlatformLocalization
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.copy
import com.glyphdraft.ui.resources.cut
import com.glyphdraft.ui.resources.paste
import com.glyphdraft.ui.resources.select_all
import org.jetbrains.compose.resources.stringResource

private class FieldMenuWords(
    override val copy: String,
    override val cut: String,
    override val paste: String,
    override val selectAll: String,
) : PlatformLocalization

/** Compose has words of its own, but keeps those of the language that the process had first. */
@Composable
internal actual fun FieldMenuInAppLanguage(content: @Composable () -> Unit) {
    val words =
        FieldMenuWords(
            copy = stringResource(Res.string.copy),
            cut = stringResource(Res.string.cut),
            paste = stringResource(Res.string.paste),
            selectAll = stringResource(Res.string.select_all),
        )
    CompositionLocalProvider(LocalLocalization provides words, content = content)
}
