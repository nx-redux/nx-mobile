/*
 *     Copyright (C) 2021  Filippo Scognamiglio
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#include "jnistring.h"

#include <cstring>

#include "utf8.h"

JniString::JniString(JNIEnv *env, jstring javaString) :
    env(env), javaString(javaString) {
    // Kotlin hands nullable strings through (a Variable's key or value); JNI aborts on a null under CheckJNI.
    nativeString = javaString != nullptr ? env->GetStringUTFChars(javaString, nullptr) : nullptr;
}

JniString::~JniString() {
    if (nativeString != nullptr) env->ReleaseStringUTFChars(javaString, nativeString);
}

std::string JniString::stdString() {
    return nativeString != nullptr ? std::string(nativeString) : std::string();
}

jstring newSafeJString(JNIEnv* env, const char* s) {
    if (s == nullptr) return env->NewStringUTF("");
    size_t n = std::strlen(s);
    if (libretrodroid::Utf8::isJniSafe(s, n)) return env->NewStringUTF(s);
    std::u16string wide = libretrodroid::Utf8::toUtf16(s, n);
    return env->NewString(reinterpret_cast<const jchar*>(wide.data()), (jsize) wide.size());
}

jobjectArray newSafeJStringArray(JNIEnv* env, const std::vector<std::string>& values) {
    jclass stringClass = env->FindClass("java/lang/String");
    if (stringClass == nullptr) return nullptr;
    jobjectArray result = env->NewObjectArray((jsize) values.size(), stringClass, nullptr);
    env->DeleteLocalRef(stringClass);
    if (result == nullptr) return nullptr;
    for (size_t i = 0; i < values.size(); i++) {
        jstring value = newSafeJString(env, values[i]);
        env->SetObjectArrayElement(result, (jsize) i, value);
        env->DeleteLocalRef(value);
    }
    return result;
}
