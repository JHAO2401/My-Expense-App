package com.example.myexpenseapp.data.entity


/** A recognized text line or word in image coordinates, with its actual rotated text height. */
internal data class ReceiptTextFragment(
    val text: String,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val angle: Double
)

/** Store recognised text and possible missing quantities. */
internal data class ReceiptOcrLayout(
    val text: String,
    val merchantHints: List<String>,
    val missingQuantities: List<ReceiptTextFragment> = emptyList()
)

