package com.dptshell.protector

import java.io.File

/** Mirrors the subset of dpt.jar's CLI flags exposed as workflow_dispatch inputs. */
data class ProtectOptions(
    val excludeAbi: String = "",      // comma separated: x86,x86_64
    val keepClasses: Boolean = false, // -K
    val smaller: Boolean = false,     // -S
    val noSign: Boolean = false,      // -x
    val debug: Boolean = false        // --debug
)

sealed class ProtectState {
    object Idle : ProtectState()
    data class Uploading(val message: String) : ProtectState()
    data class Building(val message: String) : ProtectState()
    data class Downloading(val message: String) : ProtectState()
    data class Done(val file: File) : ProtectState()
    data class Failed(val message: String, val runUrl: String? = null) : ProtectState()
}
