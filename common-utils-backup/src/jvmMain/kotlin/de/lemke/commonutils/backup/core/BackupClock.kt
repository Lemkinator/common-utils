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
package de.lemke.commonutils.backup.core

import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/** The export time as ISO-8601 text with the UTC offset, cut to seconds. It feeds the clock of the [BackupEngine]. */
public fun backupTimestamp(now: OffsetDateTime): String = formatOffsetStamp(now.truncatedTo(ChronoUnit.SECONDS))
