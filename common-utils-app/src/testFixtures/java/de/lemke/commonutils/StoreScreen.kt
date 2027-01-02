/*
 * Copyright 2024-2026 Leonard Lemke
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.lemke.commonutils

/** The `@Config` qualifiers of the screens that Google Play pictures show. */
public object StoreScreen {
    /** 1080 x 1920 pixels. */
    public const val PHONE: String = "w432dp-h768dp-port-night-400dpi"
    public const val PHONE_LIGHT: String = "w432dp-h768dp-port-notnight-400dpi"

    /** 2560 x 1440 pixels. */
    public const val TABLET: String = "sw720dp-w1280dp-h720dp-xlarge-land-night-320dpi"
    public const val TABLET_LIGHT: String = "sw720dp-w1280dp-h720dp-xlarge-land-notnight-320dpi"

    /** 1440 x 2560 pixels. */
    public const val TABLET_PORTRAIT: String = "sw720dp-w720dp-h1280dp-xlarge-port-night-320dpi"
}
