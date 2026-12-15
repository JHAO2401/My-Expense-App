# Moo On Setup Guide

This guide explains how to run the app with your own Supabase project. Your users, records, and uploaded files are stored in that project.

## Requirements

- Android Studio and the Android SDK required by [app/build.gradle.kts](../app/build.gradle.kts). The project currently uses compile SDK 37.
- A device or emulator running Android 8.0 / API 26 or later.
- A Supabase account and an internet connection.
- Node.js and npm if you want to run the database checks.

## Bill reminders and savings reset

Tap a recurring bill, then **Mark as done** to advance to the next scheduled date. Daily, weekly and monthly reminders show a countdown before you can mark the next occurrence complete. Early completion advances one occurrence. Overdue reminders skip missed dates and keep the selected time and monthly anchor day. The app records the reminder status independently of payments.

For a savings goal, long-press the card and choose **Reset savings progress**. Confirm the goal name to reset its progress to zero. The wallet ledger and contribution history stay available.

## 1. Create a Supabase project

1. Sign in to the [Supabase Dashboard](https://supabase.com/dashboard).
2. Choose an organization and create a new project.
3. Enter the project name, database password, and region.
4. Wait until the project is ready.

The database password is for database administration. The Android app uses a project URL and publishable key instead.

## 2. Install the database

1. Open [supabase/expense_db.sql](../supabase/expense_db.sql) in Android Studio.
2. Copy the entire file.
3. In your own Supabase project, open **SQL Editor**, create a query, paste the SQL, and click **Run**.
4. Confirm that the query finishes successfully before starting the app.

The file includes all 14 application tables, Auth profile creation, financial and social RPC functions, triggers, Row Level Security (RLS), and private Storage access. Run this complete file rather than a table-only schema export.

In **Table Editor**, check for tables such as `app_user`, `wallet`, and `transaction_record`. In **Storage**, check for the private `app-media` bucket.

Keep the Data API enabled and the `public` schema exposed. If you disabled the Data API during project creation, enable it under **Integrations → Data API**. See the [official Android quickstart](https://supabase.com/docs/guides/getting-started/quickstarts/kotlin).

This installer targets a new Supabase project. It contains the current table definitions and one definition of each database function, grouped by feature. Run it as a whole.

The Android app checks form values before submitting requests. Database checks enforce record ownership, exact amounts, atomic balances, participant consent, and safe retries across devices.

### Split modes

In Split bill, tap or pull down **Mode** beside **Items**:

- **Default**: assign receipt units to participants as before.
- **Equal**: divide the full receipt equally. Item names, quantities and amounts are displayed without checkboxes or assignment controls.
- **Percentage**: replace item rows with participant names and percentage fields. Values allow two decimal places. The combined total cannot exceed 100% and must reach exactly 100% before confirmation.

The host selects the mode and can edit any percentage, including a guest's. Joined participants can edit only their own percentage. Both Custom and Group splits support these modes. Changing the mode resets assignments and percentages; changing financial shares invalidates earlier payment confirmations. Everyone reviews and confirms the new amount before saving. Receipt and base-currency remainders are distributed in cents so shares conserve the bill total.

### Paying for another participant

In the split summary, tap a participant's avatar or use **Lend to** to cover their assigned receipt share. Review the amount before confirming. The X discards an unconfirmed choice. Covering a share includes its portion of taxes, fees and discounts.

Each participant confirms their page. A participant whose full share is covered can confirm without a payment card. The payer reviews the combined amount and the items covered for each person. Saving the split charges each payer once and records the covered amounts as debts. When two participants cover each other's shares, each pays the amount they agreed to cover and the debts offset.

The borrower's page shows the remaining debt. Only the two people involved can select **Settle** to record repayment.

In **Records → All**, open **Settle** directly from an outstanding debt. You can record a full or partial repayment. A fully settled debt drops out of the list. Long-press to delete a loan you recorded before it has been paid or offset. **Retry previous request** checks a submission after a connection interruption.

## 3. Copy the connection settings

Open the project's **Connect** panel and copy:

- **Project URL**, such as `https://YOUR_PROJECT_REF.supabase.co`
- **Publishable key**, beginning with `sb_publishable_`

You can also find the keys under **Settings → API Keys**. Both values must belong to the same project.

Use the client publishable key. Do not put a database password, Secret key, or service-role key in the Android configuration. See the [official API key guide](https://supabase.com/docs/guides/getting-started/api-keys).

## 4. Create the local configuration file

Create a file named **`supabase.local.properties`** in the project root, beside `settings.gradle.kts`:

```text
MyExpenseApp/
├── app/
├── docs/
├── supabase/
│   └── expense_db.sql
├── settings.gradle.kts
└── supabase.local.properties
```

Add these two lines and replace both placeholders with the values from your own project:

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_REPLACE_WITH_YOUR_PUBLISHABLE_KEY
```

Do not add quotation marks. Make sure the filename does not end in `.txt`.

This file is separate from Android Studio's `local.properties`, which contains the Android SDK path. Your Supabase configuration is ignored by Git, so each person downloading the source needs to create their own file.

Gradle reads the file through [app/build.gradle.kts](../app/build.gradle.kts) and generates `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_PUBLISHABLE_KEY`. [SupabaseClientProvider.kt](../app/src/main/java/com/example/myexpenseapp/Shared/data/remote/SupabaseClientProvider.kt) uses those values to create the client. Leave the generated `BuildConfig` file unchanged.

## 5. Configure email authentication

### Sign-up and sign-in

In **Authentication → Sign In / Providers → Email**, confirm that email sign-in and new user registration are enabled.

Hosted Supabase projects require email confirmation by default. When confirmation is enabled, open the confirmation link sent to your inbox, then return to Moo On to finish signing in. See the [official password authentication guide](https://supabase.com/docs/guides/auth/passwords).

### Password reset

Under **Authentication → URL Configuration → Redirect URLs**, add and save:

```text
myexpenseapp://auth/reset-password
```

Open password-reset emails on the phone where the app is installed. The link should open the app's reset-password screen.

The registration confirmation Site URL should point to your confirmation landing page. Keep it separate from the password-reset callback. See the [official redirect URL guide](https://supabase.com/docs/guides/auth/redirect-urls).

### Email delivery

Supabase's default email service only sends to authorized organization team addresses and has limited sending capacity. You can use your own organization member address for initial testing. To send confirmation or reset emails to other recipients, configure custom SMTP in the project's Authentication email settings.

Follow the [official SMTP setup guide](https://supabase.com/docs/guides/auth/auth-smtp) for the current delivery restrictions and configuration.

## 6. Build and run

1. Open the complete project root in Android Studio.
2. Let Android Studio configure its SDK path and install any SDK components requested by the project.
3. Select **Sync Project with Gradle Files**.
4. Select your device or emulator and click **Run**.
5. Register an account in the app and complete email confirmation if required.

Changing the URL or key requires rebuilding and reinstalling the app. An existing APK keeps the configuration used when it was compiled.

Each Supabase project has its own Auth users and application data. Accounts, transactions, and uploads from another project are not copied automatically.

### Share an APK with another Android phone

For a directly installable test build, run these commands from the project root in PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug "-Pandroid.injected.testOnly=false"
Copy-Item .\app\build\outputs\apk\debug\app-debug.apk .\Moo-On.apk -Force
```

Send **Moo-On.apk** as a file. The recipient should download the complete file, open it from Files / Downloads, and install it on Android 8.0 or later. They do not need Android Studio or a local Supabase configuration; the APK already contains the connection settings used during its build.

In Android Studio, **Build → Generate Bundle(s) / APK(s) → Generate APK(s)** with the debug variant also creates a signed, installable APK. The toolbar **Run** action can produce an APK marked `testOnly`, which is intended for installation through ADB. See the [official build guide](https://developer.android.com/build/build-for-release).

The main signed APK is the file to share. An `.aab` or `app-release-unsigned.apk` needs additional packaging/signing. Keep the same signing key for later updates, as explained in the [official signing guide](https://developer.android.com/studio/publish/app-signing).

## 7. Verify the connection

1. Register a test account in the app.
2. In your project, open **Authentication → Users** and check that the account appears.
3. Check `app_user` for the matching profile. After the first successful sign-in, the user should have a default wallet.
4. In your own test project, add a small test income record.
5. Check `transaction_record` and the wallet balance to confirm that saving and reading work.

The publishable key identifies the client application. After sign-in, Supabase Auth supplies the user's token, and database policies control that user's access.

## Troubleshooting

| Problem | What to check |
| --- | --- |
| `Supabase configuration is missing` | Create `supabase.local.properties` in the project root. Check both variable names and values, then rebuild. |
| `Invalid API key` or HTTP 401 | Check that the URL and publishable key come from the same project and were copied completely. Remove placeholders, quotes, and extra spaces. If the session expired, sign in again. |
| Missing table, RPC, or schema-cache error | Run the entire `expense_db.sql` in the project used by the app and confirm that the SQL succeeds. Check the Data API settings. |
| `Email not confirmed` | Open the confirmation link in your email, then return to the app and sign in. |
| `Email address not authorized` or email rate limit | Check the default service's team-address restrictions and sending limit. Configure SMTP for other recipients. |
| Password-reset link does not open the app | Save the exact redirect URI above and open the latest email on a phone with the app installed. |
| `Invalid login credentials` | Register in the selected project first. Accounts from another Supabase project are separate. |
| RLS or permission error | Confirm that the full SQL is installed and the user is signed in. Keep the supplied RLS rules enabled. |
| Cannot resolve host or connect | Check the project URL, device internet connection, and project availability. |
| `Could not complete this action` | Check Android Studio Logcat and the corresponding Supabase Auth, API, or Postgres logs for the underlying error. |

## Running checks

From the project root on Windows:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

On macOS or Linux:

```sh
./gradlew :app:testDebugUnitTest
```

For database checks, open a terminal in `tools/social-db`:

```sh
npm ci
npm test
```

The ten database suites use isolated PostgreSQL fixtures and read the same `expense_db.sql` delivered with the project. They cover complete installation, repeated installation, financial limits, social/chat permissions, group cards, receipt splits, account permissions, atomic wallet transfers, group removal during live splits, Default/Equal/Percentage allocation permissions and saving, and personal lending, exact change, bilateral offsets, full/partial repayments, private wallet visibility and retry protection. They do not write to a real Supabase project.

## Sharing the source

Share the app source, Gradle wrapper, `supabase/expense_db.sql`, and documentation. Keep your actual `supabase.local.properties` out of Git commits and source ZIP files. Each recipient should follow this guide with their own project and create their own local configuration.
