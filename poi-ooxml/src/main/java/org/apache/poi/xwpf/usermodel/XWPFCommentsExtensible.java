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

import com.microsoft.schemas.office.word.x2018.wordml.cex.CTCommentExtensible;
import com.microsoft.schemas.office.word.x2018.wordml.cex.CTCommentsExtensible;
import com.microsoft.schemas.office.word.x2018.wordml.cex.CommentsExtensibleDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;

/**
 * The comments extensible part of a document ({@code word/commentsExtensible.xml}), which holds
 * for each comment, by its durable id, the time it was made in UTC. The durable id of a comment
 * is in the comments ids part, see {@link XWPFCommentsIds}.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no entries, and saving the
 * document writes it back unchanged.
 *
 * @since 6.1.0
 */
public class XWPFCommentsExtensible extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XWPFCommentsExtensible.class);

    private CTCommentsExtensible ctCommentsExtensible;
    private Map<String, CTCommentExtensible> entries;

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    public XWPFCommentsExtensible(PackagePart part) {
        super(part);
    }

    /**
     * Construct an empty part for a new document.
     */
    public XWPFCommentsExtensible() {
        ctCommentsExtensible = CTCommentsExtensible.Factory.newInstance();
    }

    @Override
    protected void onDocumentRead() throws IOException {
        try (InputStream is = getPackagePart().getInputStream()) {
            ctCommentsExtensible = CommentsExtensibleDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getCommentsExtensible();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", getPackagePart().getPartName());
        }
        entries = null;
    }

    @Override
    protected void commit() throws IOException {
        if (ctCommentsExtensible == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTCommentsExtensible.type.getName().getNamespaceURI(), "commentsExtensible"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctCommentsExtensible.save(out, xmlOptions);
        }
    }

    /**
     * Gets the underlying XML bean of the part. The entries are looked up again after
     * this is called, as the bean can be used to change them.
     *
     * @return the XML bean, or {@code null} if the part could not be parsed
     */
    public CTCommentsExtensible getCtCommentsExtensible() {
        entries = null;
        return ctCommentsExtensible;
    }

    /**
     * Gets the entry for the comment with the given durable id. The first entry is returned
     * if there are several.
     *
     * @param durableId the durable id, in hexadecimal; the case of the letters does not matter
     * @return the entry, or {@code null} if there is none
     */
    public CTCommentExtensible getCommentExtensible(String durableId) {
        if (durableId == null || ctCommentsExtensible == null) {
            return null;
        }
        if (entries == null) {
            Map<String, CTCommentExtensible> map = new HashMap<>();
            for (CTCommentExtensible entry : ctCommentsExtensible.getCommentExtensibleArray()) {
                String key = XWPFCommentsExtended.key(entry.xgetDurableId());
                if (key != null) {
                    map.putIfAbsent(key, entry);
                }
            }
            entries = map;
        }
        return entries.get(durableId.toUpperCase(Locale.ROOT));
    }


    /**
     * Adds an entry for the comment with the given durable id.
     */
    CTCommentExtensible addCommentExtensible(String durableId) {
        if (ctCommentsExtensible == null) {
            throw new IllegalStateException(getPackagePart().getPartName() + " could not be parsed, so it cannot be changed");
        }
        // the entries come before the extension list
        CTCommentExtensible entry = ctCommentsExtensible.insertNewCommentExtensible(
                ctCommentsExtensible.sizeOfCommentExtensibleArray());
        entry.xsetDurableId(XWPFCommentsExtended.hex(durableId));
        entries = null;
        return entry;
    }

    /**
     * Removes the entries for the given durable id.
     */
    void removeCommentExtensible(String durableId) {
        if (durableId == null || ctCommentsExtensible == null) {
            return;
        }
        String key = durableId.toUpperCase(Locale.ROOT);
        CTCommentExtensible[] array = ctCommentsExtensible.getCommentExtensibleArray();
        for (int i = array.length - 1; i >= 0; i--) {
            if (key.equals(XWPFCommentsExtended.key(array[i].xgetDurableId()))) {
                ctCommentsExtensible.removeCommentExtensible(i);
            }
        }
        entries = null;
    }
}
