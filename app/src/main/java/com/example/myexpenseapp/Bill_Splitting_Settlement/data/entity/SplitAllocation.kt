package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** List the available bill splitting modes. */
@Serializable
internal enum class SplitAllocationMode { DEFAULT, EQUAL, PERCENTAGE }

