package com.megu.phone

/**
 * Option A of the plan (docs/bitchord-full.md): BitChord's music features stay compiled in and are
 * hidden from the screens, nothing is deleted. One switch for all of it: `true` hides them,
 * `false` brings the BitChord screens back. Each hidden place checks this flag at its entry point.
 */
object MeguMusic {
    const val HIDE = true
}
