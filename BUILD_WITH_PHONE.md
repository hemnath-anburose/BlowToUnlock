# Build Blow2Unlock APK using only your phone

This project includes a GitHub Actions workflow that builds the APK in the cloud. You do not need Android Studio or a PC, but you do need a GitHub account and a browser.

1. Sign in to GitHub in your phone browser and create a **new public or private repository** named `Blow2Unlock`.
2. Upload the contents of this project folder to the repository. Keep the `.github/workflows/android.yml` file in exactly that path. If your mobile browser hides dot-folders, enable desktop-site mode or use GitHub's web upload interface.
3. Commit the files to the `main` branch.
4. Open the repository's **Actions** tab. Select **Build Blow2Unlock APK** and tap **Run workflow** if it has not started automatically.
5. Wait for the workflow to finish successfully. Open the completed run and scroll to **Artifacts**.
6. Download `Blow2Unlock-debug-apk`, extract the ZIP, and install `app-debug.apk` on your Android phone. Android may ask you to allow installs from that browser or file manager.

## Important prototype limits

- This is an app-open prototype. It does not listen while the display is off.
- It uses microphone audio heuristics, not a physical airflow sensor. Other loud or breath-like sounds may trigger it; sensitivity needs testing and tuning on the target phone.
- It does not unlock the phone or bypass Android security. Face unlock remains controlled by Android.
- The APK is a debug build, not a Play Store release.
