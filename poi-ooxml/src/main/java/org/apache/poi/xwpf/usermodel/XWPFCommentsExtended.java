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

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.word.x2012.wordml.CTCommentEx;
import com.microsoft.schemas.office.word.x2012.wordml.CTCommentsEx;
import com.microsoft.schemas.office.word.x2012.wordml.CommentsExDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STLongHexNumber;

/**
 * The comments extended part of a document ({@code word/commentsExtended.xml}), which says
 * for each comment which comment it replies to and whether it is resolved. An entry belongs
 * to the comment whose last paragraph has its {@code w15:paraId} as {@code w14:paraId}.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no entries, and saving the
 * document writes it back unchanged.
 *
 * @since 6.1.0
 */
public class XWPFCommentsExtended extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XWPFCommentsExtended.class);

    private CTCommentsEx ctCommentsEx;
    private Map<String, CTCommentEx> entries;

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    public XWPFCommentsExtended(PackagePart part) {
        super(part);
    }

    /**
     * Construct an empty part for a new document.
     */
    public XWPFCommentsExtended() {
        ctCommentsEx = CTCommentsEx.Factory.newInstance();
    }

    @Override
    protected void onDocumentRead() throws IOException {
        try (InputStream is = getPackagePart().getInputStream()) {
            ctCommentsEx = CommentsExDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getCommentsEx();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", getPackagePart().getPartName());
        }
        entries = null;
    }

    @Override
    protected void commit() throws IOException {
        if (ctCommentsEx == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTCommentsEx.type.getName().getNamespaceURI(), "commentsEx"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctCommentsEx.save(out, xmlOptions);
        }
    }

    /**
     * Gets the underlying XML bean of the part. The entries are looked up again after
     * this is called, as the bean can be used to change them.
     *
     * @return the XML bean, or {@code null} if the part could not be parsed
     */
    public CTCommentsEx getCtCommentsEx() {
        entries = null;
        return ctCommentsEx;
    }

    /**
     * Gets the entry for the comment whose last paragraph has the given {@code w14:paraId}.
     * The first entry is returned if there are several.
     *
     * @param paraId the paragraph id, in hexadecimal; the case of the letters does not matter
     * @return the entry, or {@code null} if there is none
     */
    public CTCommentEx getCommentEx(String paraId) {
        if (paraId == null || ctCommentsEx == null) {
            return null;
        }
        if (entries == null) {
            Map<String, CTCommentEx> map = new HashMap<>();
            for (CTCommentEx entry : ctCommentsEx.getCommentExArray()) {
                String key = key(entry.xgetParaId());
                if (key != null) {
                    map.putIfAbsent(key, entry);
                }
            }
            entries = map;
        }
        return entries.get(paraId.toUpperCase(Locale.ROOT));
    }

    /**
     * Adds an entry for the comment whose last paragraph has the given {@code w14:paraId}.
     */
    CTCommentEx addCommentEx(String paraId) {
        CTCommentEx entry = requireBean().addNewCommentEx();
        entry.xsetParaId(hex(paraId));
        entries = null;
        return entry;
    }

    /**
     * Removes the entries for the given {@code w14:paraId}. The entries of the replies to
     * that comment stay, and no longer say what they reply to.
     */
    void removeCommentEx(String paraId) {
        if (paraId == null || ctCommentsEx == null) {
            return;
        }
        String key = paraId.toUpperCase(Locale.ROOT);
        CTCommentEx[] array = ctCommentsEx.getCommentExArray();
        for (int i = array.length - 1; i >= 0; i--) {
            if (key.equals(key(array[i].xgetParaId()))) {
                ctCommentsEx.removeCommentEx(i);
            } else if (key.equals(key(array[i].xgetParaIdParent()))) {
                array[i].unsetParaIdParent();
            }
        }
        entries = null;
    }

    private CTCommentsEx requireBean() {
        if (ctCommentsEx == null) {
            throw new IllegalStateException(getPackagePart().getPartName() + " could not be parsed, so it cannot be changed");
        }
        return ctCommentsEx;
    }

    /**
     * @return the hexadecimal number as an XML value
     */
    static STLongHexNumber hex(String value) {
        STLongHexNumber number = STLongHexNumber.Factory.newInstance();
        number.setStringValue(value);
        return number;
    }

    /**
     * @return the hexadecimal number as it is compared, or {@code null} if there is none
     */
    static String key(STLongHexNumber number) {
        String value = number == null ? null : number.getStringValue();
        return value == null ? null : value.toUpperCase(Locale.ROOT);
    }
}
