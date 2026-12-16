# GymLog - Agent Context Documentation

Project knowledge: [context/CONTEXT.md](context/CONTEXT.md).

## Project Overview
GymLog is an Android workout tracking application built with Kotlin. It allows users to log exercises, track training sessions, manage workouts, monitor weight progress, and sync data via Dropbox cloud storage.

## Technology Stack

### Core Technologies
- **Language**: Kotlin 2.0.21
- **Android SDK**: minSdk 34, targetSdk 35, compileSdk 35
- **Build System**: Gradle 8.13.0 with Kotlin DSL
- **Architecture**: MVC pattern with Activities and Fragments

### Key Dependencies
- **Room Database**: 2.6.1 (local data persistence)
- **Navigation Component**: 2.8.9 (fragment navigation)
- **Material Design**: 1.12.0
- **ViewBinding**: Enabled for type-safe view references
- **Dropbox SDK**: 7.0.0 (cloud backup/sync)
- **MPAndroidChart**: v3.1.0 (weight progress charts)
- **Flexbox**: 3.0.0 (flexible layouts)
- **Lifecycle Components**: LiveData and ViewModel
- **Kotlin Coroutines**: For async operations

## Project Structure

### Package Organization
```
org.oar.gymlog/
├── model/              # Data models (Exercise, Workout, Training, etc.)
├── room/               # Room database (entities, DAOs, database)
├── service/            # Business logic services
│   ├── dropbox/       # Dropbox integration
│   ├── dumper/        # Data export/import
│   └── statCalculations/ # Statistics calculations
├── ui/                 # UI layer organized by feature
│   ├── main/          # Main activity with bottom navigation
│   ├── training/      # Training session UI
│   ├── exercises/     # Exercise management
│   ├── workout/       # Workout management
│   ├── weight/        # Weight tracking
│   ├── common/        # Shared UI components
│   └── registry/      # Training registry
├── util/               # Utilities and extensions
├── exceptions/         # Custom exceptions
└── Init.kt            # Application initialization
```

### Key Architecture Patterns

#### Database Layer
- **Room Database**: Single database instance (`AppDatabase`) with multiple DAOs
- **Entity Mapping**: Models implement `EntityMappable` interface for Room entity conversion
- **Thread Management**: Custom `SafeLooper` for database operations (`DatabaseExts.dbThread`)
- **Type Converters**: Custom converters for complex data types

#### UI Layer
- **Base Activities**: 
  - `BindingAppCompatActivity`: ViewBinding setup
  - `DatabaseAppCompatActivity`: Database loading with fade-in animation
  - `ResultLauncherAppCompatActivity`: Activity result handling
- **Custom Components**: Extensive set of custom views for gym-specific UI
- **List Handlers**: Custom RecyclerView adapters for different data types
- **Dialogs**: Custom dialog fragments for user interactions

#### Data Flow
- **In-Memory Cache**: `Data` object holds loaded data (exercises, workouts, etc.)
- **Initialization**: `Init.kt` handles app startup, permissions, and data loading
- **Async Operations**: Coroutines with custom thread management for database operations

## Build and Development Commands

### Building the Project
```bash
# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Install on connected device
./gradlew installDebug
```

### Running Tests
```bash
# Unit tests
./gradlew test

# Instrumented tests
./gradlew connectedAndroidTest
```

### Code Quality
```bash
# Run lint checks
./gradlew lint

# Clean build
./gradlew clean
```

## Key Components and Patterns

### Database Operations
- Always use `dbThread { db -> ... }` for database operations
- For suspend functions, use `dbThreadSuspend { ... }`
- Database instance accessed via `Context.db` extension property
- Single database instance cached in `DatabaseExts._db`

### Model-Entity Conversion
- Models implement `EntityMappable<T>` interface
- Use `toEntity()` method to convert models to Room entities
- DAOs return entities, convert to models in business logic

### UI Activity Pattern
1. Extend `DatabaseAppCompatActivity<T>` where T is ViewBinding type
2. Implement `onLoad()` for database operations (runs on background thread)
3. Implement `onDelayedCreate()` for UI setup (runs on main thread after load)
4. Use `preLoad()` for initial UI setup before database load

### Navigation
- Uses Navigation Component with `mobile_navigation.xml`
- Bottom navigation in MainActivity with 5 destinations:
  - Workouts, Exercises (Muscles), Stats, History, Preferences
- Custom navigation via intents for detailed views

### Custom UI Components
- **ExerciseImageView**: Displays exercise images with muscle masks
- **HistoryCalendarView**: Custom calendar with muscle group visualization
- **NumberModifierView**: Increment/decrement controls for numbers
- **TrainingFloatingActionButton**: FAB with training-specific behavior
- **Custom ListView Components**: Simplified RecyclerView implementations

### Services
- **DataBaseDumperService**: Export/import database as JSON
- **InitialDataService**: Load initial exercise data from assets
- **NotificationService**: Training timer notifications
- **PeriodCalculationService**: Weight period calculations
- **DropboxApiWrapper**: Dropbox API integration

## Important Files and Locations

### Configuration
- `build.gradle.kts` (root): Project-level build configuration
- `app/build.gradle.kts`: App-level dependencies and configuration
- `gradle/libs.versions.toml`: Version catalog for dependencies
- `settings.gradle.kts`: Gradle settings and repositories

### Database
- `room/AppDatabase.kt`: Main Room database definition
- `room/entities/`: Room entity classes
- `room/daos/`: Data Access Objects
- `room/Converters.kt`: Type converters for Room

### Models
- `model/Exercise.kt`: Exercise model with variations and muscles
- `model/Training.kt`: Training session model
- `model/Workout.kt`: Workout template model
- `model/Weight.kt`: Weight tracking model
- `model/Bit.kt`: Individual exercise log entry

### UI Structure
- `ui/main/MainActivity.kt`: Main entry point with bottom navigation
- `ui/main/history/HistoryFragment.kt`: Training history with calendar
- `ui/main/stats/StatsFragment.kt`: Statistics and weight charts
- `ui/training/TrainingActivity.kt`: Active training session
- `ui/registry/RegistryActivity.kt`: Training logging interface

### Assets
- `app/src/main/assets/initialData.json`: Default exercise data
- `app/src/main/assets/masks/`: Muscle group visualization masks
- `app/src/main/assets/ic_icon.svg`: App icon
- `app/src/main/assets/ic_logo.svg`: App logo

## Common Patterns

### Error Handling
- Custom exceptions in `exceptions/` package
- `LoadException`: Data loading errors
- `SaveException`: Data saving errors
- `InternalException`: Internal application errors

### Extensions
- Heavy use of Kotlin extension functions for cleaner code
- Organized by category in `util/extensions/`:
  - `CommonExts.kt`: General extensions
  - `ComponentsExts.kt`: UI component extensions
  - `DatabaseExts.kt`: Database operation extensions
  - `PreferencesExts.kt`: SharedPreferences extensions
  - `MessagingExts.kt`: Toast and messaging extensions
  - `RedirectionExts.kt`: Navigation extensions

### Preferences
- Managed via AndroidX Preference library
- Defined in `ui/main/preferences/PreferencesDefinition.kt`
- Accessed via `PreferencesExts` extension functions

## Data Initialization

### First Launch Flow
1. MainActivity checks if data is loaded (`Data.exercises.isEmpty()`)
2. If empty, loads from Room database
3. If database empty, prompts user to import or load default data
4. Default data loaded from `assets/initialData.json` via `InitialDataService`
5. Data cached in `Data` object for app lifecycle

### Data Loading
- Muscles loaded from enum (fixed set)
- Exercises, variations, gyms loaded from database
- Training sessions, workouts, weights loaded on demand
- Current training session tracked in `Data.training`

## Testing

### Current Test Coverage
- Minimal test coverage (example tests only)
- One meaningful test: `PeriodCalculationTest.kt`
- Test files located in:
  - `app/src/test/java/` (unit tests)
  - `app/src/androidTest/java/` (instrumented tests)

### Adding Tests
- Follow existing test structure in `ExampleUnitTest.kt`
- Use JUnit 4 for unit tests
- Use AndroidX Test for instrumented tests

## Important Notes

### Thread Safety
- Database operations must use `dbThread` or `dbThreadSuspend`
- UI updates must run on main thread (`runOnUiThread`)
- Custom `SafeLooper` used for background thread management

### Performance Considerations
- Images loaded as assets (not drawable resources)
- Large datasets loaded in batches with progress reporting
- Database operations run on dedicated background thread
- Custom list views for performance optimization

### Dropbox Integration
- Uses Dropbox SDK for cloud backup/restore
- OAuth flow handled via `DropboxOAuthUtil`
- File operations wrapped in coroutines
- Progress reporting for large file operations

### Weight System
- Supports both metric (kg) and imperial (lbs) systems
- Conversion parameters configurable in preferences
- Weight stored as integers (hundredths of units)
- Period-based weight tracking with modifications

## Development Guidelines

### Adding New Features
1. Create model classes in `model/` package
2. Create Room entities and DAOs if database persistence needed
3. Implement UI in appropriate `ui/` subpackage
4. Follow existing patterns for activities/fragments
5. Use custom components where appropriate
6. Add database operations using `dbThread` pattern

### Code Style
- Kotlin idiomatic code
- Extension functions for utilities
- Minimal comments (code should be self-documenting)
- Compact code style (avoid unnecessary nesting)
- Follow existing naming conventions

### Dependencies
- All dependencies managed via `libs.versions.toml`
- Prefer stable versions (at least 7 days old)
- Use version catalog, avoid direct version numbers in build files

## Known Limitations

### Testing
- Limited test coverage
- No integration tests
- No UI tests

### Architecture
- No dependency injection framework
- Manual dependency management
- Tight coupling between UI and data layers in some areas

### Build
- ProGuard currently disabled
- No code coverage reporting
- No automated CI/CD configuration