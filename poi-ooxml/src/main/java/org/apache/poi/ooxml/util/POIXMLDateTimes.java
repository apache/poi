/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */

package org.apache.poi.ooxml.util;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;

import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlAnySimpleType;

/**
 * Reads the {@code xsd:dateTime} values of the Office formats, which are written with or
 * without an offset from UTC, as the classes of {@code java.time}.
 *
 * @since 6.1.0
 */
@Internal
public final class POIXMLDateTimes {
    private POIXMLDateTimes() {
    }

    /**
     * Gets a date and time as it is written, without the offset from UTC if it has one.
     *
     * @param value the attribute or element, can be {@code null}
     * @return the date and time, or {@code null} if there is none or it cannot be read
     */
    public static LocalDateTime toLocalDateTime(XmlAnySimpleType value) {
        TemporalAccessor parsed = parse(value);
        if (parsed instanceof OffsetDateTime offset) {
            return offset.toLocalDateTime();
        }
        return (LocalDateTime) parsed;
    }

    /**
     * Gets a time that is in UTC by its definition: one written without an offset is taken
     * as UTC.
     *
     * @param value the attribute or element, can be {@code null}
     * @return the time, or {@code null} if there is none or it cannot be read
     */
    public static Instant toInstantUtc(XmlAnySimpleType value) {
        TemporalAccessor parsed = parse(value);
        if (parsed instanceof OffsetDateTime offset) {
            return offset.toInstant();
        }
        return parsed == null ? null : ((LocalDateTime) parsed).toInstant(ZoneOffset.UTC);
    }

    private static TemporalAccessor parse(XmlAnySimpleType value) {
        String text = value == null ? null : value.getStringValue();
        if (text == null) {
            return null;
        }
        try {
            return DateTimeFormatter.ISO_DATE_TIME.parseBest(text.trim(), OffsetDateTime::from, LocalDateTime::from);
        } catch (DateTimeException e) {
            return null;
        }
    }
}
