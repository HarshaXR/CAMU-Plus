package app.camuplus.ui.screens

import androidx.compose.runtime.staticCompositionLocalOf

/** Opens the "What is Auto Leave" sheet, hosted in CamuRoot so it can cover the nav bar. */
val LocalOpenAutoLeaveHelp = staticCompositionLocalOf<() -> Unit> { {} }

/** Slides in the full-screen leave history page, hosted in CamuRoot. */
val LocalOpenLeaveHistory = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the "Buy me a coffee" sheet, hosted in CamuRoot. */
val LocalOpenCoffee = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the "Why 75%?" attendance explainer sheet, hosted in CamuRoot. */
val LocalOpenAttendanceHelp = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the CAMU+ Pro sheet, hosted in CamuRoot. */
val LocalOpenPro = staticCompositionLocalOf<() -> Unit> { {} }
