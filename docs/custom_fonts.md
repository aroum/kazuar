# Custom fonts

Open **Themes & Appearance → Font** to select **System default**, **Monospace**, or an imported font. **Import font** opens the Android document picker and selects the font after validation. **Remove imported font** removes it from the list; removing the selected font returns to the system default.

Supported files: standalone **TTF and OTF**, including patched **Nerd Fonts**. Maximum: **6 MiB per file**, **8 MiB across the imported library**, and 16 entries. TTC, WOFF, and WOFF2 are not supported.

The selected font is used for key labels, long-press popups, key previews, hints, suggestion text, clipboard text, and preference screens. Missing characters fall back to Android's system fonts. To display a Nerd Font icon in a custom layout, paste its Unicode glyph into the key label, or use an XML character reference such as `&#xF013;`. Supplementary private-use characters such as `&#xF0001;` are supported too. The chosen font must actually contain the glyph; importing a regular unpatched font does not add icons.

**Export settings** and **Export full backup** include the imported font files and the selected font. Settings-only exports remain JSON; full exports remain ZIP. No access to the original document or its URI is required after import or restore. Old backups without font settings remain supported.

Fonts are stored privately in device-protected storage so the keyboard can use them before the first unlock. Invalid fonts are rejected before changing preferences. Restore publishes immutable files before committing settings, so a failed restore can roll back to the previous font. Unreferenced revisions are reclaimed when the bounded 64 MiB font store needs space; revisions needed by an unfinished restore are retained.

## Проверка на устройстве

1. Импортировать TTF/OTF Nerd Font в **Themes & Appearance → Font**. Проверить образец с буквами, цифрами и иконками.
2. Проверить выбранный шрифт на клавишах, в подсказках, предпросмотре и при долгом нажатии. Добавить в свою раскладку подпись `&#xF013;` или `&#xF0001;`.
3. Выбрать системный шрифт, затем импортированный. Проверить размеры и отсутствие обрезанных подписей.
4. Экспортировать настройки и полный бэкап. Импортировать на чистой установке: шрифт и его выбор должны восстановиться.
5. Попробовать импортировать повреждённый файл и файл больше 6 МиБ: должно появиться сообщение об ошибке, текущий шрифт должен сохраниться.
6. Удалить выбранный шрифт из списка: должен включиться системный.
