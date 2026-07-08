package com.example.model

data class PdfTextBlock(
    val id: String,
    val text: String,
    val xPercentage: Float, // 0f to 1f representation of x coordinate on page
    val yPercentage: Float, // 0f to 1f representation of y coordinate on page
    val widthPercentage: Float,
    val heightPercentage: Float,
    val fontSize: Float = 14f,
    val fontFamily: String = "SansSerif",
    val colorHex: String = "#000000",
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: String = "Left", // Left, Center, Right
    val letterSpacing: Float = 0f,
    val lineHeight: Float = 1.2f
)
