# Graph Report - Dozzie  (2026-11-30)

## Corpus Check
- 128 files · ~73,929 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 58 file(s) not represented in the graph (top: .xml 33, .bin 8, .properties 7)
- WARNING: 58 of 186 files seen (31%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 959 nodes · 2596 edges · 69 communities (34 shown, 35 thin omitted)
- Extraction: 89% EXTRACTED · 11% INFERRED · 0% AMBIGUOUS · INFERRED: 280 edges (avg confidence: 0.91)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Compose UI Primitives
- App Links & Navigation
- User Preferences & Settings
- Auth & UI Composables
- Game Screens & UI
- Project Blueprint & AI Design
- Animation Composables
- Character Animation (HTML Rigs)
- Speech Recognition
- Floating Bubble Compose UI
- Floating Service Lifecycle
- Dozzie UI Components
- Home Screen Widgets
- Main Activity Entry Point
- App Screen Design Docs
- Koala Drawing Functions
- Whack-a-Mole Game
- Capybara Drawing Canvas
- Service Compose Lifecycle
- Fox Drawing Canvas
- Otter Drawing Canvas
- Game SVG Art
- Core App Features
- Pet Head Avatar Components
- Mini-Game Mechanics
- App Launcher Icons
- Microphone Permission
- Float Freely Onboarding
- Pet Selection Screen
- Home Action Icons
- Paw Art Assets
- Meet Dozzie Onboarding
- Animal Rig & Food Art
- Capybara & Fox Food Art
- Overlay Permission Screen
- Brand Logo Assets
- Choose Dozzie Screen
- Drawable Game Thumbnails
- Sign In Screen
- Live App State (Fox)
- Custom Shape Utilities
- Pet Peek Canvas
- Animal Paw Icons
- Tilt Game Art
- Navigation Bar
- Sleep Animation
- Tic-Tac-Toe Logic
- App Visual Assets
- Koala Rig Data
- Self-Hosted AI Models
- Fox Motion Test
- Gemini Nano
- Capybara Rig Node
- Koala Rig Node
- Otter Rig Node

## God Nodes (most connected - your core abstractions)
1. `HomeScreen()` - 45 edges
2. `AppPreferences` - 38 edges
3. `SettingsScreen()` - 31 edges
4. `FloatingKoalaService` - 27 edges
5. `Dozzie` - 17 edges
6. `KoalaCanvas()` - 16 edges
7. `NavGraph()` - 16 edges
8. `RockPaperScissorsScreen()` - 14 edges
9. `ComposeOwner` - 13 edges
10. `MemoryMatchScreen()` - 13 edges

## Surprising Connections (you probably didn't know these)
- `PetIllustration()` --calls--> `CapybaraCanvas()`  [INFERRED]
  app/src/main/java/com/athif/dozzie/ChooseDozzieScreen.kt → app/src/main/java/com/athif/dozzie/CapybaraCanvas.kt
- `HomeScreen()` --calls--> `CapybaraCanvas()`  [INFERRED]
  app/src/main/java/com/athif/dozzie/HomeScreen.kt → app/src/main/java/com/athif/dozzie/CapybaraCanvas.kt
- `RpsPetCanvas()` --calls--> `CapybaraCanvas()`  [INFERRED]
  app/src/main/java/com/athif/dozzie/RockPaperScissorsScreen.kt → app/src/main/java/com/athif/dozzie/CapybaraCanvas.kt
- `PetPeekCanvas()` --calls--> `CapybaraPeekCanvas()`  [INFERRED]
  app/src/main/java/com/athif/dozzie/PetPeekCanvas.kt → app/src/main/java/com/athif/dozzie/CapybaraCanvas.kt
- `TypewriterGreeting()` --calls--> `petName()`  [INFERRED]
  app/src/main/java/com/athif/dozzie/ChatOverlay.kt → app/src/main/java/com/athif/dozzie/HomeScreen.kt

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Shared File Eat / Reject Interaction Protocol Across All Character Rigs** — dozzie_art_capybara_capybara_motion_test_v1_eatsmall, dozzie_art_capybara_capybara_motion_test_v1_eatbig, dozzie_art_fox_fox_motion_test_v1_eatsmall, dozzie_art_fox_fox_motion_test_v1_eatbig, dozzie_art_koala_koala_motion_test_v5_eatsmall, dozzie_art_koala_koala_motion_test_v5_eatbig, dozzie_art_otter_otter_motion_test_v1_eatsmall, dozzie_art_otter_otter_motion_test_v1_eatbig [INFERRED 0.95]
- **CSS Class Emotion State Machine Implemented Across All Character Rigs** — dozzie_art_capybara_capybara_motion_test_v1_setclass, dozzie_art_fox_fox_motion_test_v1_setclass, dozzie_art_koala_koala_motion_test_v5_setclass, dozzie_art_otter_otter_motion_test_v1_setclass [INFERRED 0.95]
- **Auto-Blink Random Loop Pattern Across All Character Rigs** — dozzie_art_capybara_capybara_motion_test_v1_blink, dozzie_art_fox_fox_motion_test_v1_blink, dozzie_art_koala_koala_motion_test_v5_blink, dozzie_art_otter_otter_motion_test_v1_blink [INFERRED 0.95]
- **Dozzie App Onboarding Flow** — docs_dozzie_app_screens_onboarding_screen_meet_dozzie, docs_dozzie_app_screens_onboarding_screen_float_freely, docs_dozzie_app_screens_auth_screen, docs_dozzie_app_screens_pet_selection_screen, docs_dozzie_app_screens_overlay_permission_screen, docs_dozzie_app_screens_home_screen [EXTRACTED 1.00]

## Communities (69 total, 35 thin omitted)

### Community 1 - "App Links & Navigation"
Cohesion: 0.07
Nodes (24): AppLinks, Bedtime, GalleryPickerActivity, BubbleSizeCard(), BubbleSizeRow(), Chevron(), CircleIconButton(), DeleteCard() (+16 more)

### Community 2 - "User Preferences & Settings"
Cohesion: 0.08
Nodes (14): AppPreferences, FeedingState, Dragging, Eating, Idle, Missed, FoodItem, foodsForPet() (+6 more)

### Community 3 - "Auth & UI Composables"
Cohesion: 0.05
Nodes (13): AuthScreen(), ChatBackdrop(), ChatBackdropMode, FakeFrost, ChatInputBar(), ChatsDrawer(), DozzieChatOverlay(), PlusOption (+5 more)

### Community 4 - "Game Screens & UI"
Cohesion: 0.07
Nodes (33): petName(), ActionButton(), Bubble(), fmtTime(), MemoryCard(), MemoryMatchScreen(), ModeChoiceCard(), CarouselDots() (+25 more)

### Community 5 - "Project Blueprint & AI Design"
Cohesion: 0.08
Nodes (43): Animation Library Choice (Lottie or Rive), App Onboarding Flow, Avatar Roster (5 Animals), Backend (TypeScript on Node), Build Curriculum (7 Phases), Pet Character Animation States, Circle and Crop Region Selection, Competitor: Circle to Search (+35 more)

### Community 7 - "Character Animation (HTML Rigs)"
Cohesion: 0.08
Nodes (36): blink() - Capybara Auto-Blink, eatBig() - Capybara Large File Reject Sequence, eatSmall() - Capybara Small File Eat Sequence, eyes() - Capybara Eye State Controller, file_prop SVG Element - Capybara File Document Prop, fly() - Capybara Prop Animation Helper, mouth() - Capybara Mouth State Controller, set() - Capybara Emotion State Setter (+28 more)

### Community 11 - "Dozzie UI Components"
Cohesion: 0.13
Nodes (8): KoalaHead(), PageDots(), PrimaryButton(), FloatFreelyScreen(), MeetDozzieScreen(), PageProgressButton(), OverlayPermissionScreen(), ReassuranceRow()

### Community 12 - "Home Screen Widgets"
Cohesion: 0.17
Nodes (15): BubbleIconToggle(), CareShelf(), CareShelfItem(), CountdownBubble(), ExclamationIcon(), formatCountdown(), LightningIcon(), MoodPaws() (+7 more)

### Community 14 - "App Screen Design Docs"
Cohesion: 0.17
Nodes (16): Ask About My Screen Feature, Welcome / Authentication Screen, Dozzie Awake/Sleep Status Indicator, Bottom Navigation Bar (Home, Chats, Pets, Settings), Display Over Other Apps Android Permission, Dozzie Koala Mascot, Feed a File Feature, Dozzie Floating Bubble (+8 more)

### Community 16 - "Koala Drawing Functions"
Cohesion: 0.22
Nodes (10): drawArmNails(), drawArms(), drawBody(), drawHeadGroup(), drawLeaf(), KoalaCanvas(), KoalaPaths, KoalaPeekCanvas() (+2 more)

### Community 17 - "Whack-a-Mole Game"
Cohesion: 0.26
Nodes (9): ActionButton(), animRise(), ChipState, fmtTime(), HoleCell(), HoleState, MoleCanvas(), starPath() (+1 more)

### Community 18 - "Capybara Drawing Canvas"
Cohesion: 0.26
Nodes (8): CapybaraCanvas(), CapybaraPaths, CapybaraPeekCanvas(), drawCapyArms(), drawCapyBody(), drawCapyHeadGroup(), ovalC(), safeAnim()

### Community 20 - "Fox Drawing Canvas"
Cohesion: 0.26
Nodes (8): drawFoxArms(), drawFoxBody(), drawFoxHeadGroup(), FoxCanvas(), FoxPaths, FoxPeekCanvas(), ovalF(), safeAnim()

### Community 21 - "Otter Drawing Canvas"
Cohesion: 0.26
Nodes (8): drawOtterArms(), drawOtterBody(), drawOtterHeadGroup(), OtterCanvas(), OtterPaths, OtterPeekCanvas(), ovalO(), safeAnim()

### Community 22 - "Game SVG Art"
Cohesion: 0.23
Nodes (12): Card Game (Memory Match), Game Thumbnail: Memory Match, Game Thumbnail: Rock Paper Scissors, Rock Paper Scissors Game, Game Thumbnail: Tic-Tac-Toe, Tic-Tac-Toe Grid Game (X and O), RPS Hand Gesture Illustration: Paper, Paper Hand Gesture (flat open hand/document shape) (+4 more)

### Community 23 - "Core App Features"
Cohesion: 0.24
Nodes (11): Action: Ask About My Screen, Action: Feed a File, Dozzie Koala Pet Character, Dozzie Bubble Feature (Floating Overlay), Navigation Tab: Chats, Navigation Tab: Home, Navigation Tab: Pets, Navigation Tab: Settings (+3 more)

### Community 24 - "Pet Head Avatar Components"
Cohesion: 0.38
Nodes (8): CapybaraHeadAvatar(), PetHeaderHead(), FoxHeadAvatar(), KoalaHeadAvatar(), OtterHeadAvatar(), drawHeadInCircle(), HeadBounds, PetFace()

### Community 25 - "Mini-Game Mechanics"
Cohesion: 0.38
Nodes (11): Phone Tilt Accelerometer Mechanic, Ball Rolling Physics Mechanic, Card Flipping Memory Mechanic, Memory Match Game Thumbnail, Rock Paper Scissors Game Thumbnail, Tic Tac Toe Game Thumbnail, Tilt Phone Game Thumbnail, Tilt the Ball Game Thumbnail (+3 more)

### Community 26 - "App Launcher Icons"
Cohesion: 0.29
Nodes (10): Dozzie App Launcher Icon (hdpi, square) - green background with Android robot silhouette and grid pattern, with drop shadow, Dozzie App Launcher Icon (hdpi, round) - green circular background with Android robot silhouette and grid pattern, with drop shadow, Dozzie App Launcher Icon (mdpi, square) - green background with Android robot silhouette and grid pattern, with drop shadow, Dozzie App Launcher Icon (mdpi, round) - green circular background with Android robot silhouette and grid pattern, with drop shadow, Dozzie App Launcher Icon (xhdpi, square) - green background with Android robot silhouette and grid pattern, with drop shadow, Dozzie App Launcher Icon (xhdpi, round) - green circular background with Android robot silhouette and grid pattern, with drop shadow, Dozzie App Launcher Icon (xxhdpi, square) - green background with white Android robot silhouette and grid pattern, prominent drop shadow, Dozzie App Launcher Icon (xxhdpi, round) - green circular background with white Android robot silhouette and grid pattern, prominent drop shadow (+2 more)

### Community 28 - "Float Freely Onboarding"
Cohesion: 0.36
Nodes (9): Onboarding Screen 2 - Float Freely (Try Dozzie Out), Dozzie Koala Mascot (Floating Widget), Drag Him CTA Button, Float Freely Feature - Draggable Overlay Widget, Headline: Try Dozzie Out, Phone Screen Mockup with Chat Interface, Skip Button, Subtext: Tap him, then drag him anywhere on the screen (+1 more)

### Community 29 - "Pet Selection Screen"
Cohesion: 0.31
Nodes (9): Choose your Dozzie – Pet Selection Screen, Carousel Navigation: Left/Right Arrow Buttons for Pet Selection, Color Scheme: Off-white background, dark navy typography, grey/pink koala illustration, CTA Button: Choose Koala – dark navy rounded pill, Layout Pattern: Vertically centred carousel with title top, label+description below character, CTA pinned to bottom, Pagination Dots: 3 total options, first selected (active), Dozzie Pet Option: Koala, Koala Description: Sleepy, calm and always cozy. (+1 more)

### Community 30 - "Home Action Icons"
Cohesion: 0.61
Nodes (8): Feed Action Icon, Play Action Icon, Rest Action Icon, Wake / Sunrise Icon, Crab (Otter Food Item), Fish (Otter Food Item), Scallop (Otter Food Item), Otter Character Rig v1

### Community 31 - "Paw Art Assets"
Cohesion: 0.57
Nodes (8): Capybara Paw Mask (SVG), Capybara Paw Design (SVG), Fox Paw Mask (SVG), Fox Paw Design (SVG), Koala Paw Mask (SVG), Koala Paw Design (SVG), Otter Paw Mask (SVG), Otter Paw Design (SVG)

### Community 32 - "Meet Dozzie Onboarding"
Cohesion: 0.48
Nodes (7): Onboarding Screen 1 - Meet Dozzie, Dozzie Koala Mascot Illustration, Next Button CTA, Onboarding Flow, Page Indicator Dots (2 pages, page 1 active), Skip Button, Tagline: A cozy koala who lives on your screen and helps whenever you tap him

### Community 33 - "Animal Rig & Food Art"
Cohesion: 0.60
Nodes (6): Capybara Character Rig v1, Fox Character Rig v1, Eucalyptus Sprig (Koala Food), Gum Blossom (Koala Food), Gumnuts (Koala Food), Koala Character Rig v3

### Community 34 - "Capybara & Fox Food Art"
Cohesion: 0.60
Nodes (6): Capybara Food: Grass, Capybara Food: Lily Pad, Capybara Food: Watermelon, Fox Food: Berries, Fox Food: Egg, Fox Food: Mouse

### Community 35 - "Overlay Permission Screen"
Cohesion: 0.53
Nodes (6): Dozzie Floating Koala Bubble Overlay, Android 'Display over other apps' Permission, Allow the Bubble - Display Over Other Apps Permission Screen, UI Headline: 'Let Dozzie float', Primary CTA Button: 'Open settings', Three Trust/Reassurance Points for Overlay Permission

### Community 36 - "Brand Logo Assets"
Cohesion: 0.47
Nodes (6): Dozzie Logo with Koala-O Mark (white background) — wordmark 'dozzie' with the first 'o' replaced by a cute grey koala face illustration; 'zz' letters rendered in salmon/peach pink, remaining letters in dark navy; rounded sans-serif typeface, Dozzie Logo with Koala-O Mark (transparent background) — identical to koala-o variant but exported with transparent background for use on coloured surfaces; wordmark with koala face replacing first 'o', salmon 'zz', dark navy remaining letters, Dozzie Stacked Logo Final (white background) — stacked two-part brand mark: 'dozzie' wordmark (with 'zz' in salmon/peach, remaining letters in dark navy, standard circular 'o') above a large cute grey koala face illustration peeking upward with round ears, pink inner ear accents, dark nose, rosy cheeks, Dozzie Stacked Logo (transparent background) — same stacked layout as stacked_final with wordmark above koala illustration but exported with transparent background; visually identical content to stacked_final, Dozzie Wordmark (text-only, white background) — text-only brand mark spelling 'dozzie' in a rounded bold sans-serif typeface; 'zz' letters in salmon/peach pink, all other letters (d, o, i, e) in dark navy/charcoal; no koala illustration present, Login Koala Illustration — standalone cute koala face/head illustration used on the login or authentication screen; grey rounded koala head peeking upward, large round ears with white and pink inner ear details, dark oval nose, small black eyes with white highlights, rosy pink cheek blushes; no text; transparent or white background

### Community 39 - "Drawable Game Thumbnails"
Cohesion: 1.00
Nodes (5): Memory Match Game Thumbnail - two cards, one blue with a paw print and one white with a heart, with a sparkle; card-matching mini-game icon, Rock Paper Scissors Game Thumbnail - a rock (grey sphere), paper (document), and scissors illustrated as mini-game icon, Tic Tac Toe Game Thumbnail - a 3x3 grid with red X marks and blue O circles, diagonal winning line drawn; classic board game mini-game icon, Tilt the Ball Game Thumbnail - a blue 3D ball rolling on a yellow platform with motion lines and sparkle; tilt/accelerometer mini-game icon, Whack a Mole Game Thumbnail - a cute cartoon brown mole peeking out of a hole in a green mound, rounded square card; whack-a-mole mini-game icon

### Community 40 - "Sign In Screen"
Cohesion: 0.40
Nodes (5): Sign In Screen - Welcome to Dozzie, Authentication Method: Continue with Google, Legal Footer: Terms and Privacy Policy links, Dozzie Koala Mascot Illustration, Trust Signal: Google-only sign-in reassurance

### Community 41 - "Live App State (Fox)"
Cohesion: 0.70
Nodes (5): Live Current State Screenshot - Play with Foxie Screen, Mini Games: Rock Paper Scissors, Tic-tac-toe, Memory Match, Tilt the Ball, Pet Character: Foxie, Pet Status Display: Doing okay! with circular progress ring, Play Screen Feature

### Community 44 - "Animal Paw Icons"
Cohesion: 1.00
Nodes (4): Capybara Paw Icon, Fox Paw Icon, Koala Paw Icon, Otter Paw Icon

### Community 45 - "Tilt Game Art"
Cohesion: 0.50
Nodes (4): Tilt/Accelerometer Phone Game, Game Thumbnail: Tilt Phone, Game Thumbnail: Tilt the Ball, Tilt the Ball Maze Game

### Community 52 - "App Visual Assets"
Cohesion: 1.00
Nodes (3): Dozzie App Logo - wordmark 'dozzie' with dark and salmon-pink letters above a cute cartoon koala face peeking up, Dozzie Brand Wordmark - the text 'dozzie' in rounded bold font with dark charcoal letters and salmon-pink 'zz' highlight, Login Koala Illustration - large cute cartoon koala face in grey with pink ears and cheeks, peeking up from bottom; used on login/splash screen

## Knowledge Gaps
- **73 isolated node(s):** `FakeFrost`, `Idle`, `Dragging`, `Eating`, `Missed` (+68 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 235 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **35 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `HomeScreen()` connect `User Preferences & Settings` to `App Links & Navigation`, `Auth & UI Composables`, `Game Screens & UI`, `Animation Composables`, `Home Screen Widgets`, `Koala Drawing Functions`, `Navigation Bar`, `Capybara Drawing Canvas`, `Sleep Animation`, `Fox Drawing Canvas`, `Otter Drawing Canvas`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 7 inferred relationships involving `HomeScreen()` (e.g. with `CapybaraCanvas()` and `foodsForPet()`) actually correct?**
  _`HomeScreen()` has 7 INFERRED edges - model-reasoned connections that need verification._
- **What connects `FakeFrost`, `Idle`, `Dragging` to the rest of the system?**
  _73 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Compose UI Primitives` be split into smaller, more focused modules?**
  _Cohesion score 0.055190823172931246 - nodes in this community are weakly interconnected._
- **Why does `FloatingKoalaService` connect `Floating Service Lifecycle` to `User Preferences & Settings`, `Floating Bubble Compose UI`, `Service Teardown`, `Service Binding`, `Service Compose Lifecycle`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `SettingsScreen()` (e.g. with `NavGraph()` and `petName()`) actually correct?**
  _`SettingsScreen()` has 2 INFERRED edges - model-reasoned connections that need verification._
- **Should `App Links & Navigation` be split into smaller, more focused modules?**
  _Cohesion score 0.06502816180235535 - nodes in this community are weakly interconnected._