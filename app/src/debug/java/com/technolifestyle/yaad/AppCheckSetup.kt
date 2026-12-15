package com.technolifestyle.yaad

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

fun installAppCheck() {
	Firebase.appCheck.installAppCheckProviderFactory(
		DebugAppCheckProviderFactory.getInstance(),
	)
}
