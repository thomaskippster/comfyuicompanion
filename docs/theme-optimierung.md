# Theme-/Styling-Optimierung (Dark + Light)

Zentrale Styling-Quelle, gültig für beide Modi:

- `ui/theme/CreativeStudioPalette` – alle Farben (Dark/Light getrennt),
  u. a. `buttonHover`/`buttonPress`, `warningBackground`/`warningForeground`
  (jetzt Konstanten statt Inline-`new Color`), Statusfarben
  `STATUS_OK`/`STATUS_WARNING`/`STATUS_ERROR`.
- `ui/theme/DesignTokens` – einzige Font-Familien-Erkennung
  (Segoe UI → Inter → SansSerif) und `font(...)`.
- `ui/ThemeManager` – `applyTheme(dark)` setzt UIManager-Defaults aus der
  Palette (kein hartkodiertes `0x2A3148` mehr); mode-aware Accessoren
  (`getButtonHoverColor`, `getWarningBackgroundColor`,
  `getStatus*Color`, `getInputBackgroundColor`, `font(...)`).
- `ui/UiKit` – Font-Factory (`font`, `bodyFont`, `boldFont`, `titleFont`)
  und mode-aware `cardBackground`/`panelBackground`/`inputBackground`.
- `ui/StandardDialog` – Dialog-Chrome (Padding, Typografie, Button-Bar)
  nutzt jetzt `DesignTokens.font(...)`.

Umgestellt auf diese Helfer (ohne Geschäftslogik-Änderung):
`MainHeaderBar`, `DashboardView`, `MainDashboardPanel` (Statusfarbe),
`MainSystemTrayHandler` (Fallback-Icon), `StandardDialog`.

Verifikation: `CreativeStudioThemeTest` (5) + `DesignSystemTest` (2) grün
(WCAG-AA Dark/Light, Button-Hover/Press, Font-Factory, Accessoren folgen
`applyTheme`). App live im Light Mode geprüft; Dark Mode per Tests belegt
(die automatisierte GUI-Checkbox bleibt in dieser Umgebung wirkungslos).

Zweite Runde: alle 332 `new Font("SansSerif"/"Segoe UI"/"Inter", ...)`-Literale
in Panels/Dialogen/Buildern auf `UiKit.font(...)` umgestellt (0 Restliterale);
Status-/Grenzfarben in `MiraSpriteView`, VideoArchitect-Panels und
`DashboardConsolePanel` auf Palette/`ThemeManager` umgestellt.

Dritte Runde: `new Color`-Treffer von 189 auf 113 gesenkt. Neue Palette-Tokens:
`READY_GREEN`, `PARTIAL_AMBER`, `DOWNLOADING_BLUE`, `BADGE_EMERALD/INDIGO/AMBER/MUTED`,
`ERROR_RED`, `SUCCESS_TEAL`, Status-Paare Light/Dark (`statusOk/statusWarn/statusRed/
statusInfo`), Alert-/NSFW-Paare, `PILL_READY_*`/`PILL_MISSING_*` und Helfer
`withAlpha`. Umgestellt u. a.: alle Card-Builder, SceneCardCellRenderer,
Tabellen-Statusfarben (Blueprint/Civitai/HuggingFace), `CivitaiLegalLicensePanel`,
`PromptMatrixGridDialog.CellView` (vorher dark-only hartkodiert), Autocomplete-Popup,
Lifecycle-/Legal-/OpenCV-Dialoge. Neuer Test `statusAndAlertHelpersDifferByMode`
(8/8 grün).

Vierte Runde (Unterdialoge): Die Ursache für abgeschnittene Eingabefelder war
das Muster `setSize(W, H)` vor dem Inhalt + fehlendes `pack()` (GridBag-
Minimumgrößen quetschen Felder). Neues `UiKit.fitDialog(dialog, minW, minH)`:
`pack()` nach dem Inhalt, Größe = max(Mindestgröße, bevorzugte Größe),
`setMinimumSize` + `setResizable(true)` + zentriert. Angewendet auf 21 Dialoge
(u. a. ApiKeys/Download/Paths/MainSettings, Lifecycle, Bridge, Civitai-Version,
DownloadArchive, GenerationMetadata, PromptHistory, StorageCleaner, SceneEdit,
OpenCV, VideoPreview, PromptMatrix, RecentGenerations, FirstRun,
VideoArchitectAutoconfig, ApiKeysDialog). `Color.GRAY`-Hinweise (10 Stellen)
auf `ThemeManager.getTextSecondaryColor()` umgestellt. Feintunen („Sampling“):
alle 6 Labels explizit `ThemeManager.getTextColor()`, Content-Hintergrund
`getCardBackgroundColor()`, `UiKit.fitDialog(dialog, 560, 240)` statt `pack()`.
Verifikation: Compile + `CreativeStudioThemeTest`/`DesignSystemTest` grün,
`package` erfolgreich, App live im Light Mode gestartet (Dashboard sauber).
Live-Klickdurchgang durch alle Unterdialoge blieb in dieser Umgebung blockiert
(SendInput/Foreground-Fokus + Koordinaten-Skalierung), daher ist die
Dialog-Prüfung statisch + per Compile/Test verifiziert, nicht visuell
dialogweise.

Bekannte Restpunkte (peripher, keine Dark-only-Farben):
- Per-Karten-Builder (Civitai/HuggingFace/Blueprint/Video) behalten
  Gradient-/Hover-Literale; `MiraOverlay` nutzt absichtlich `setLayout(null)`
  (schwebendes Overlay), `VideoPreviewSceneCoordinator` `setBounds` (Preview).
- Weitere `new Font("SansSerif", ...)`-Literale in Panels/Dialogen können
  schrittweise auf `UiKit.font(...)` umgestellt werden.
