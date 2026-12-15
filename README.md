# Moo On

An Android app for tracking expenses, managing budgets and savings, and splitting bills with friends.

## Features

- Income and expense records, wallet cards, and reports
- Budgets, savings goals, and bill reminders
- Receipt scanning and shared bills
- Friends, groups, and private chat
- English and Chinese, multiple currencies, and light/dark themes

Built with Kotlin, Jetpack Compose, and Supabase.

## Screenshots

| Sign In | Home | Reports |
|---------|------|---------|
| <img src="docs/screenshots/01-sign-in.png" width="200"/> | <img src="docs/screenshots/02-home.png" width="200"/> | <img src="docs/screenshots/03-reports.png" width="200"/> |

## Getting Started

1. Open the project in Android Studio.
2. Create your own Supabase project and run [expense_db.sql](supabase/expense_db.sql).
3. Create [supabase.local.properties](supabase.local.properties) in the project root with your project URL and publishable key.
4. Sync Gradle, run the app, and register an account.

See the [detailed setup guide](docs/SETUP.md) for configuration, email settings, and troubleshooting.

## Testing

- Android unit tests: `gradlew.bat :app:testDebugUnitTest`
- Database checks: run `npm ci` and `npm test` inside `tools/social-db`

UI and artwork documentation is in [docs/branding](docs/branding).

## License

This project is for personal and educational use.
