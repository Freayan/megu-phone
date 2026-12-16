# Brief: Agent 6 (Desktop UX)

> **Start here:** read `docs/handoff/README.md`, `docs/handoff/TEMPLATE.md` and
> `docs/handoff/05-player.md`. Build and run before changing anything.

## Mission
Make the desktop app feel like a PC app instead of a stretched phone app, without
changing how the Android app looks or behaves.

## Tasks
1. Window: resizable, a sensible minimum size (for example 800x560), and remember size,
   position and maximized state using the storage Agent 3 built. Window title "Megu".
2. Navigation: keep the bottom bar on narrow widths; switch to a side navigation rail on
   wide windows (use a width breakpoint).
3. Layout: adaptive grids (`GridCells.Adaptive`) instead of fixed column counts, a
   maximum content width on very large windows, and Details/Profile screens that use
   wide space well.
4. Mouse: hover highlights, pointer cursor on clickable items, wheel scrolling, visible
   scrollbars, and a way to scroll horizontal rows with the mouse (chevron buttons or
   drag).
5. Keyboard: sensible Tab order with visible focus, a shortcut to focus Search
   (`Ctrl+F` or `/`), `Esc` and `Alt+Left` (and the mouse back button) to go back, Enter
   to activate. Coordinate shortcuts with the player's.
6. Polish: selectable and copyable text where useful, crisp rendering on high-DPI
   screens, and an on-disk image cache so scrolling does not refetch covers.
7. Check smoothness when scrolling large grids; fix obvious jank.

## Constraints
- Android must look and behave the same. Shrinking the desktop window to phone width
  should look like the phone layout.
- No new features beyond desktop ergonomics.
- The real app icon belongs to Agent 7.

## Deliverable
`docs/handoff/06-desktop-ux.md`, including the breakpoints used, the shortcut list, and
any screens you did not get to.

## Done when
The window resizes cleanly from about 800 px wide to 4K, everything is reachable by mouse
and keyboard, and Android shows no layout regressions.
