# ChatGPT API setup for WrestleMania Showdown

The Android app now includes Gemini and a ChatGPT option for Corner Coach.

## Security design

- The Android APK/AAB does **not** contain an OpenAI API key.
- Android calls the Firebase callable function `openAiCornerCoach`.
- The function requires Firebase Authentication and Firebase App Check.
- The OpenAI key is read only by the server function from Firebase Secret Manager.
- The ChatGPT provider is used for Corner Coach. Existing Gemini scouting and Gemini post-match analysis remain unchanged.

## One-time server setup

An adult project owner/guardian should manage the OpenAI API account, any billing, and the server secret. Do not paste an API key into ChatGPT, source files, Android resources, `.env`, or GitHub.

From the repository root, after Firebase CLI is authenticated to the same Firebase project used by this app:

1. Set the server secret when prompted:

   ```bash
   firebase functions:secrets:set OPENAI_API_KEY
   ```

2. Deploy only the new callable function:

   ```bash
   firebase deploy --only functions:openAiCornerCoach
   ```

3. Build and install the Android app. In **RINGSIDE AI INTELLIGENCE**, choose **CHATGPT API** for Corner Coach. Choose **GEMINI** to return to the existing Gemini chat.

The first ChatGPT request will not work until the secret is configured and the callable function is deployed. Gemini continues to work without this setup.

## Build outputs

The Android workflow continues to build and upload the debug APK and debug AAB. The desktop CMake workflow is unchanged and continues to package Windows, Linux, and macOS outputs.
