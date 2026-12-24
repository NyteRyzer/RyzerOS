package com.ryzer.os

/** The look you have now, as a console style sees it. */
fun Ryzer.look() = Look(cfg.homeLayout, cfg.theme, cfg.bootStyle, cfg.soundPack, cfg.themeMode, cfg.dayNight, cfg.themeMix.toMap())

private fun Ryzer.wear(look: Look) {
    cfg.homeLayout = look.home; cfg.bootStyle = look.boot; cfg.soundPack = look.sounds
    cfg.themeMode = look.themeMode; cfg.dayNight = look.dayNight
    cfg.themeMix.clear(); cfg.themeMix.putAll(look.mix)
    if (look.theme in themes) setTheme(look.theme)   // a deleted custom theme: keep the current one
    applyMixSideEffects()
    applyThemeMode(); checkSoon()
    accentOverride = null
    cfg.save()
    applyHomeLayout()
}

/** Puts on a console style: its Home, theme, boot animation and sounds. With [keep], your own look is kept for [restoreLook]. */
fun Ryzer.applyStyle(id: String, keep: Boolean = true) {
    cfg.previousLook = if (keep) Styles.previousToKeep(cfg.previousLook, cfg.consoleStyle, look()) else null
    cfg.consoleStyle = Styles.byId(id).id
    wear(Styles.byId(id).look)
}

/** Back to the look from before the first console style. */
fun Ryzer.restoreLook() {
    val back = cfg.previousLook ?: return
    cfg.previousLook = null
    cfg.consoleStyle = Styles.of(back)
    wear(back)
}
