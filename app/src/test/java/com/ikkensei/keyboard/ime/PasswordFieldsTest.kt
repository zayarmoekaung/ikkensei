package com.ikkensei.keyboard.ime

import android.text.InputType.TYPE_CLASS_NUMBER
import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
import android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_URI
import android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordFieldsTest {
    @Test fun passwords() {
        assertTrue(isPasswordField(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD))
        assertTrue(isPasswordField(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_WEB_PASSWORD))
        assertTrue(isPasswordField(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or TYPE_TEXT_FLAG_NO_SUGGESTIONS))
        assertTrue(isPasswordField(TYPE_CLASS_NUMBER or TYPE_NUMBER_VARIATION_PASSWORD))
    }

    @Test fun ordinaryFields() {
        assertFalse(isPasswordField(TYPE_CLASS_TEXT))
        assertFalse(isPasswordField(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        // Same number as TYPE_NUMBER_VARIATION_PASSWORD, but in a text field it means a web address
        assertFalse(isPasswordField(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_URI))
    }
}
