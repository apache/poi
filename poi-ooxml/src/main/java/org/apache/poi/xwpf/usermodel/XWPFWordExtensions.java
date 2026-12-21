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

package org.apache.poi.xwpf.usermodel;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.word.x2015.wordml.symex.CTSymEx;
import com.microsoft.schemas.office.word.x2018.wordml.CTExtension;
import com.microsoft.schemas.office.word.x2018.wordml.CTExtensionList;
import com.microsoft.schemas.office.word.x2026.wordml.cei.CTCommentEntityInfo;
import org.apache.poi.util.StringUtil;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDataBinding;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTrackChange;

/**
 * Reads what Word writes to a document in some of the namespaces that [MS-DOCX] (Word Extensions
 * to the Office Open XML File Format) adds to WordprocessingML. The schemas of ISO/IEC 29500 do
 * not know these attributes and elements, so the beans of the elements they are in have no
 * methods for them. They are kept when a document is read and written.
 * <p>
 * A value that is not there, or is not of its type, is returned as {@code null}.
 *
 * @since 6.1.0
 */
public final class XWPFWordExtensions {
    /** The namespace of {@code w16se:symEx} ([MS-DOCX] section 2.7) */
    public static final String NS_SYMEX = "http://schemas.microsoft.com/office/word/2015/wordml/symex";
    /** The namespace of {@code w16sdtdh:storeItemChecksum} ([MS-DOCX] section 2.11) */
    public static final String NS_SDT_DATA_HASH = "http://schemas.microsoft.com/office/word/2020/wordml/sdtdatahash";
    /** The namespace of {@code w16du:dateUtc} ([MS-DOCX] section 2.12) */
    public static final String NS_WORD16DU = "http://schemas.microsoft.com/office/word/2023/wordml/word16du";
    /** The namespace of {@code w16sdtfl:formattingAllowed} ([MS-DOCX] section 2.13) */
    public static final String NS_SDT_FORMAT_LOCK = "http://schemas.microsoft.com/office/word/2024/wordml/sdtformatlock";
    /** The namespace of {@code cei:commentEntityInfo} ([MS-DOCX] section 2.14) */
    public static final String NS_CEI = "http://schemas.microsoft.com/office/word/2026/wordml/cei";

    private static final QName SYMEX = new QName(NS_SYMEX, "symEx");
    private static final QName SYMEX_CHAR = new QName(NS_SYMEX, "char");
    private static final QName STORE_ITEM_CHECKSUM = new QName(NS_SDT_DATA_HASH, "storeItemChecksum");
    private static final QName DATE_UTC = new QName(NS_WORD16DU, "dateUtc");
    private static final QName FORMATTING_ALLOWED = new QName(NS_SDT_FORMAT_LOCK, "formattingAllowed");
    private static final QName COMMENT_ENTITY_INFO = new QName(NS_CEI, "commentEntityInfo");

    private XWPFWordExtensions() {
    }

    /**
     * Gets the time of a tracked change in UTC ({@code w16du:dateUtc}). The {@code w:date} of the
     * change is the local time of its author, in a time zone the document does not tell.
     *
     * @param change a tracked change, such as a {@code w:ins} or a {@code w:del}
     * @return the UTC time, or {@code null} if the change has none
     */
    public static Instant getDateUtc(CTTrackChange change) {
        return parseUtc(attribute(change, DATE_UTC));
    }

    /**
     * Reads a time that is in UTC by its definition: one written without a time zone is taken as UTC.
     *
     * @return the time, or {@code null} if the text is {@code null} or is not a time
     */
    static Instant parseUtc(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        try {
            return OffsetDateTime.parse(text).toInstant();
        } catch (DateTimeParseException e) {
            try {
                return LocalDateTime.parse(text).toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    /**
     * Gets the checksum of the custom XML part a content control is bound to
     * ({@code w16sdtdh:storeItemChecksum}): the Base64 text of a CRC of that part.
     *
     * @param dataBinding the {@code w:dataBinding} of a content control
     * @return the checksum as it is in the document, or {@code null} if there is none
     */
    public static String getStoreItemChecksum(CTDataBinding dataBinding) {
        return attribute(dataBinding, STORE_ITEM_CHECKSUM);
    }

    /**
     * Tells whether the content of a locked content control can still be formatted
     * ({@code w16sdtfl:formattingAllowed}). It means something only for a content control
     * whose content is locked.
     *
     * @param sdtPr the properties of a content control
     * @return whether formatting is allowed, or {@code null} if the document does not say
     */
    public static Boolean getFormattingAllowed(CTSdtPr sdtPr) {
        String value = attribute(sdtPr, FORMATTING_ALLOWED);
        if (value == null) {
            return null;
        }
        return switch (value.trim()) {
            case "1", "true", "on" -> Boolean.TRUE;
            case "0", "false", "off" -> Boolean.FALSE;
            default -> null;
        };
    }

    /**
     * Gets the symbols of a run that are written as {@code w16se:symEx}: as {@code w:sym}, a
     * character of a named font, but with a code that can be beyond U+FFFF.
     *
     * @param run a run
     * @return the symbols in the order they are in the run, an empty list if there are none.
     *         They are copies: to change one does not change the run.
     * @see #getCharacter(CTSymEx)
     */
    public static List<CTSymEx> getSymExList(CTR run) {
        if (run == null) {
            return Collections.emptyList();
        }
        List<CTSymEx> symbols = new ArrayList<>();
        try (XmlCursor cursor = run.newCursor()) {
            if (cursor.toFirstChild()) {
                do {
                    if (SYMEX.equals(cursor.getName())) {
                        XmlObject object = cursor.getObject();
                        if (object instanceof CTSymEx symEx) {
                            symbols.add(symEx);
                        } else {
                            // the schema of a run does not have this element, so it has no type
                            try {
                                symbols.add(CTSymEx.Factory.parse(object.xmlText()));
                            } catch (XmlException e) {
                                // not a symbol that can be read
                            }
                        }
                    }
                } while (cursor.toNextSibling());
            }
        }
        return Collections.unmodifiableList(symbols);
    }

    /**
     * Gets the character of a {@code w16se:symEx} symbol, which is to be shown in the font
     * {@link CTSymEx#getFont()} names.
     *
     * @param symbol the symbol
     * @return the character, of two {@code char} if its code is beyond U+FFFF, or {@code null}
     *         if the symbol has no code or one that is not a Unicode code point
     */
    public static String getCharacter(CTSymEx symbol) {
        // read as text: the type is of eight hexadecimal digits, and fewer are read as well
        String code = attribute(symbol, SYMEX_CHAR);
        if (code == null || code.trim().length() > 8) {
            return null;
        }
        long codePoint;
        try {
            codePoint = Long.parseLong(code.trim(), 16);
        } catch (NumberFormatException e) {
            return null;
        }
        if (codePoint <= 0 || codePoint > Character.MAX_CODE_POINT) {
            return null;
        }
        return new String(Character.toChars((int) codePoint));
    }

    /**
     * Gets what an extension list has about the entity that a comment is of
     * ({@code cei:commentEntityInfo}).
     *
     * @param extLst the extension list of an entry of the comments extensible part
     * @return the first comment entity info of the list, or {@code null} if there is none
     */
    public static CTCommentEntityInfo getCommentEntityInfo(CTExtensionList extLst) {
        if (extLst == null) {
            return null;
        }
        for (CTExtension ext : extLst.getExtArray()) {
            try (XmlCursor cursor = ext.newCursor()) {
                if (cursor.toFirstChild()) {
                    do {
                        if (COMMENT_ENTITY_INFO.equals(cursor.getName())) {
                            if (cursor.getObject() instanceof CTCommentEntityInfo info) {
                                return info;
                            }
                        }
                    } while (cursor.toNextSibling());
                }
            }
        }
        return null;
    }

    /**
     * @return the text of an attribute as it is in the document, whatever its type is,
     *         or {@code null} if there is none or it is blank
     */
    private static String attribute(XmlObject object, QName name) {
        if (object == null) {
            return null;
        }
        try (XmlCursor cursor = object.newCursor()) {
            String value = cursor.getAttributeText(name);
            return StringUtil.isBlank(value) ? null : value;
        }
    }
}
