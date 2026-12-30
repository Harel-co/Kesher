package com.harelco.kesher.util

/**
 * Phone numbers and other Latin/digit runs must not be reordered by the RTL layout.
 * Wrapping them in Unicode isolates keeps the digits in reading order inside Hebrew text.
 */
fun ltrIsolated(text: String): String = "\u2066$text\u2069"
