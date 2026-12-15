#!/usr/bin/env python3
"""Source-shape checks for the occasion form.

These are not pixel checks and they do not prove the screen looks right: the form is built in
code, so nothing here can render it. What they do catch is the exact shape of the two bugs that
shipped: a hand-picked teal label on a teal fill, and a dialog that is not allowed to scroll so
its children get squeezed over each other.
"""
import re
import sys

ROOT = "src/com/aly/hijricalendar/"
problems = []


def read(name):
    with open(ROOT + name, encoding="utf-8") as handle:
        return handle.read()


main = read("MainActivity.java")

# 1. text on the solid teal must come from the contrast helper, never a hand-picked colour.
for path in ("MainActivity.java", "SettingsActivity.java"):
    text = read(path)
    for line_no, line in enumerate(text.splitlines(), 1):
        if re.search(r"setTextColor\(\s*TEAL\s*\)", line):
            problems.append("%s:%d sets text to TEAL, which is the fill colour; use onTealText()"
                            % (path, line_no))

# 2. the form scrolls.
form = main[main.index("private void showOccasionForm"):]
form = form[:form.index("private void exportData()")]
if "new ScrollView(" not in form:
    problems.append("the occasion form is not wrapped in a ScrollView")

# 3. the two calendar pills are painted by one function, and it sets both the fill and the label.
if "paintKind(" not in form:
    problems.append("the occasion form does not paint the pills through paintKind()")
paint = main[main.index("private void paintKind("):]
paint = paint[:paint.index("private EditText styledField(")]
for needed in ("hTab.setBackground", "gTab.setBackground", "hTab.setTextColor", "gTab.setTextColor",
               "onTealText()"):
    if needed not in paint:
        problems.append("paintKind() does not set %s" % needed)

# 4. the form asks the shared conversion instead of doing its own arithmetic.
if "DateFields.toRealDay(" not in form or "DateFields.fromRealDay(" not in form:
    problems.append("the occasion form does not convert dates through DateFields")

# 5. the home page keeps its place across a rebuild, and shows what was just saved.
if "scroll.setId(R.id.home_scroll)" not in main:
    problems.append("the home scroll view has no id, so its position cannot be saved")
if "public void recreate()" not in main or "homeScroll.getScrollY()" not in main:
    problems.append("recreate() does not capture the page position")
if "afterLayout(scroll" not in main or "restoreHomeScroll(scroll)" not in main:
    problems.append("the page position is not restored after layout")
if "pendingAnchorId = id;" not in main:
    problems.append("a save does not mark the occasion to bring into view")
if "pendingAnchorId = entry.id;" not in main:
    problems.append("an undo does not mark the occasion to bring into view")
with open("res/values/ids.xml", encoding="utf-8") as handle:
    ids = handle.read()
if 'name="home_scroll"' not in ids:
    problems.append("res/values/ids.xml has no home_scroll id")

# 6. the update notice is never shown and then destroyed in the same breath. recreate() replaces
# the activity, and a dialog belongs to the activity that showed it, so the notice flashed and
# vanished before either answer could be tapped. Whatever rebuilds a screen must wait for the
# answer, and the finding itself is kept in settings so a rebuild cannot swallow it.
for path in ("MainActivity.java", "SettingsActivity.java"):
    text = read(path)
    if "UpdateCheck.prompt(" not in text:
        continue
    lines = text.splitlines()
    for index, line in enumerate(lines):
        if "UpdateCheck.prompt(" not in line:
            continue
        following = "\n".join(lines[index + 1:index + 21])
        at_rebuild = min([following.find(shape) for shape in ("recreate();", "rebuild();")
                          if following.find(shape) >= 0] or [-1])
        if at_rebuild >= 0 and "onDismiss" not in following[:at_rebuild]:
            problems.append("%s:%d shows the update notice and rebuilds the screen beside it; "
                            "a rebuild takes the notice with it, so the rebuild waits for the answer"
                            % (path, index + 1))
settings = read("SettingsActivity.java")
if "UpdateCheck.prompt(" in settings and "setOnDismissListener" not in settings:
    problems.append("SettingsActivity shows the update notice without waiting for its answer")
main_text = read("MainActivity.java")
if "Settings.updateOffered(" not in main_text or "Update.shouldOffer(" not in main_text:
    problems.append("the home screen does not put an unanswered update notice back after a rebuild")
if "Settings.setUpdateOffered(" not in read("UpdateCheck.java"):
    problems.append("a newer version is shown but not remembered, so a rebuild loses it")

# 7. every open checks, with no schedule behind it: there is no day-long gate, and what stops a
# second request is the moment of the last one, not the launch - the app asks again every time it
# comes to the front, and says so every time it finds a newer version. The time and the version are
# still recorded for the row that says when the app last looked.
update_check = read("UpdateCheck.java")
if "dueFor" in update_check or "INTERVAL_MS" in update_check:
    problems.append("the update check still has a time gate; every open should ask")
if "lastAskedAt" not in update_check or "ASK_AGAIN_MS" not in update_check:
    problems.append("the check does not ask again on a fresh open, or does not hold off a second "
                    "request from the same open")
if "setUpdateCheckedVersion(" not in update_check:
    problems.append("the check does not record when it last looked")
if "askedThisLaunch" in update_check:
    problems.append("the check is still held to one request per launch, so a resume never asks")
if "rateLimited(" not in update_check or "RATE_LIMITED" not in update_check:
    problems.append("a refused check cannot be told apart from an unreachable one")
if "HttpURLConnection" not in update_check or "new Thread(" not in update_check:
    problems.append("the check does not run off the UI thread as a single request")
if "Service" in update_check or "AlarmManager" in update_check:
    problems.append("the update check must not run from the background")

# 7b. the update installs from inside the app: the release's own APK is downloaded, checked and
# handed to the system installer, and the checks are what stand between him and a wrong file.
install_text = read("UpdateInstall.java")
manifest_text = open("AndroidManifest.xml", encoding="utf-8").read()
if "REQUEST_INSTALL_PACKAGES" not in manifest_text:
    problems.append("the manifest does not ask to install packages, so the update cannot install")
if ".UpdateFiles" not in manifest_text or "com.aly.hijricalendar.updates" not in manifest_text:
    problems.append("no provider serves the downloaded APK to the installer")
if "Update.verdict(" not in install_text:
    problems.append("the downloaded file is installed without being checked")
if "UpdateFiles.uriFor(" not in install_text or "application/vnd.android.package-archive" not in install_text:
    problems.append("the installer is not handed a content:// URI for the APK")
if "ACTION_MANAGE_UNKNOWN_APP_SOURCES" not in install_text or "canRequestPackageInstalls" not in install_text:
    problems.append("the app installs without ever asking for the install permission")
if "Update.assetIn(" not in update_check:
    problems.append("the release's own APK is never read out of the release document")

# 8. the update notice takes its light or dark from the app's own rule, not from the phone alone:
# reading the phone's mode is what put the dialog in the wrong theme whenever the app's choice and
# the phone's disagreed. And a manual check must be able to say it could not reach the server,
# instead of claiming the installed version is the latest.
if "AppTheme.dark(" not in update_check:
    problems.append("the update notice does not ask the app which theme it is in")
settings_text = read("SettingsActivity.java")
if "UpdateCheck.UNREACHABLE" not in settings_text or "UpdateCheck.RATE_LIMITED" not in settings_text:
    problems.append("the manual check cannot tell a failure or a refusal from being up to date")
if "UpdateCheck.RATE_LIMITED" not in main_text:
    problems.append("a refused check on the home screen is not reported to him")

# 9. the blue covers the name only: the words around it are ordinary text, so the line is painted
# as one string with two colours rather than handed a single colour for the whole sentence.
about = read("AboutActivity.java")
if "ForegroundColorSpan" not in about:
    problems.append("the developer line is painted in one colour; only the name should be blue")
if re.search(r'text\(t\("مطور بواسطة[^\)]*\), 14, BLUE', about):
    problems.append("the whole developer line is blue; only the name should be")

for problem in problems:
    print("form check: " + problem)
print("form checks: %d problem(s)" % len(problems))
sys.exit(1 if problems else 0)
