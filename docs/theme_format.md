# ANSI theme JSON

Kazuar accepts the same JSON theme files as Droidulator: an optional `name` and at least one `dark` or `light` object. Each mode contains exactly 16 ANSI slots. Colors must be `#RRGGBB` strings.

```json
{
  "name": "My theme",
  "dark": {
    "black": "#282828", "red": "#cc241d", "green": "#98971a", "yellow": "#d79921",
    "blue": "#458588", "magenta": "#b16286", "cyan": "#689d6a", "white": "#a89984",
    "bright_black": "#928374", "bright_red": "#fb4934", "bright_green": "#b8bb26", "bright_yellow": "#fabd2f",
    "bright_blue": "#83a598", "bright_magenta": "#d3869b", "bright_cyan": "#8ec07c", "bright_white": "#ebdbb2"
  }
}
```

See the complete [Gruvbox day/night example](samples/theme_sample.json). Import through **Themes & Appearance → Load theme from file**. Both modes follow the system's day/night setting; a single supplied mode is used in either system mode. The import limit is 32 KiB. The former role-based format is no longer supported.

`black` and `bright_white` define the background/foreground endpoints. Surface, pressed, border and secondary text tones are derived from them using component-wise neutral ramps. These ramps preserve the existing warm Gruvbox grays exactly. `blue` colors keyboard hints, `bright_yellow` colors secondary-letter hints, `bright_blue` colors menu accents, `bright_red` colors errors, and `bright_green` colors positive/autocorrection accents.

The active palette applies to keyboard text and key surfaces, suggestions, incognito/clipboard/voice controls, clipboard contents and pin icons, settings text, switches, toolbar/menu icons and dialogs. Incognito and clipboard icons are vector masks tinted with the palette foreground rather than precolored bitmaps. Fonts and their import/export behavior are independent of themes.

Settings backups and full backups include the imported ANSI JSON. Invalid palettes are rejected before applying imported settings. Built-in Gruvbox remains the default; regression tests cover its existing light and dark colors.
