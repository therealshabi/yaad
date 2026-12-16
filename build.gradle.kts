// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
	dependencies { classpath(libs.kotlin.gradle.plugin) }
}

plugins {
	alias(libs.plugins.android.application) apply false
	alias(libs.plugins.kotlin.compose) apply false
	alias(libs.plugins.ksp) apply false
	id("com.google.gms.google-services") version "4.6.0" apply false
}