package uy.kohesive.injekt

import uy.kohesive.injekt.api.InjektScope

// Probe shim of Injekt: the app objects an extension may ask for, looked up by type name.
val Injekt: InjektScope = InjektScope()
