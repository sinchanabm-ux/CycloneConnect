package com.example.cycloneconnect.cyclone

fun intensityCategory(knots: Float): String = when {
    !knots.isFinite() -> "Unavailable"
    knots < 17f -> "Below Depression threshold"
    knots < 28f -> "Depression (D)"
    knots < 34f -> "Deep Depression (DD)"
    knots < 48f -> "Cyclonic Storm (CS)"
    knots < 64f -> "Severe Cyclonic Storm (SCS)"
    knots < 90f -> "Very Severe Cyclonic Storm (VSCS)"
    knots < 120f -> "Extremely Severe Cyclonic Storm (ESCS)"
    else -> "Super Cyclonic Storm (SuCS)"
}