@CLAUDE.shared.md

# Rhythme — לימוד קצב

אפליקציית Android ללימוד קצב. המטרה: להכניס את השחקן לקצב הנכון דרך כל החושים (צליל, רטט, אור), עד שהוא מקיש את הקצב בלי להסתכל ובסוף בלי שום רמזים. במקביל הוא מכיר סולמות ונחשף לטכניקות מוזיקליות.

## טכנולוגיה
- Kotlin + Jetpack Compose + Material 3, Android 8.0 ומעלה.
- Oboe לאודיו בהשהיה נמוכה.

## החלטות עיצוב
- כל ההחלטות על המוצר והעיצוב, והבאגים הפתוחים, נמצאים ב־[docs/DESIGN.md](docs/DESIGN.md). לקרוא אותו לפני כל שינוי בממשק.
- החלטה חדשה שיניב מקבל נרשמת שם, באותו PR.

## עבודה ב־Git בריפו הזה
- עובדים ב־branch ו־PR, ו־Claude ממזג את ה־PR בעצמו אחרי שה־build עובר, בלי לחכות לאישור.

## Git identity

All commits in this repository must be authored and committed as:

    Yaniv Malka <178382401+yanivmalka@users.noreply.github.com>

Before the first commit in any session, run:

    git config user.name "Yaniv Malka"
    git config user.email "178382401+yanivmalka@users.noreply.github.com"

Never use `yaniv@users.noreply.github.com` (it belongs to an unrelated GitHub user) or placeholder emails such as `you@example.com`.
