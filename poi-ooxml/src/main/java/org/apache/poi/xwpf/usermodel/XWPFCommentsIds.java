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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.word.x2016.wordml.cid.CTCommentId;
import com.microsoft.schemas.office.word.x2016.wordml.cid.CTCommentsIds;
import com.microsoft.schemas.office.word.x2016.wordml.cid.CommentsIdsDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;

/**
 * The comments ids part of a document ({@code word/commentsIds.xml}), which gives each comment
 * a durable id: one that stays the same when the document is edited, unlike the {@code w:id}
 * of the comment. An entry belongs to the comment whose last paragraph has its
 * {@code w16cid:paraId} as {@code w14:paraId}.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no entries, and saving the
 * document writes it back unchanged.
 *
 * @since 6.1.0
 */
public class XWPFCommentsIds extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XWPFCommentsIds.class);

    private CTCommentsIds ctCommentsIds;
    private Map<String, CTCommentId> entries;

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    public XWPFCommentsIds(PackagePart part) {
        super(part);
    }

    /**
     * Construct an empty part for a new document.
     */
    public XWPFCommentsIds() {
        ctCommentsIds = CTCommentsIds.Factory.newInstance();
    }

    @Override
    protected void onDocumentRead() throws IOException {
        try (InputStream is = getPackagePart().getInputStream()) {
            ctCommentsIds = CommentsIdsDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getCommentsIds();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", getPackagePart().getPartName());
        }
        entries = null;
    }

    @Override
    protected void commit() throws IOException {
        if (ctCommentsIds == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTCommentsIds.type.getName().getNamespaceURI(), "commentsIds"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctCommentsIds.save(out, xmlOptions);
        }
    }

    /**
     * Gets the underlying XML bean of the part. The entries are looked up again after
     * this is called, as the bean can be used to change them.
     *
     * @return the XML bean, or {@code null} if the part could not be parsed
     */
    public CTCommentsIds getCtCommentsIds() {
        entries = null;
        return ctCommentsIds;
    }

    /**
     * Gets the entry for the comment whose last paragraph has the given {@code w14:paraId}.
     * The first entry is returned if there are several.
     *
     * @param paraId the paragraph id, in hexadecimal; the case of the letters does not matter
     * @return the entry, or {@code null} if there is none
     */
    public CTCommentId getCommentId(String paraId) {
        if (paraId == null || ctCommentsIds == null) {
            return null;
        }
        if (entries == null) {
            Map<String, CTCommentId> map = new HashMap<>();
            for (CTCommentId entry : ctCommentsIds.getCommentIdArray()) {
                String key = XWPFCommentsExtended.key(entry.xgetParaId());
                if (key != null) {
                    map.putIfAbsent(key, entry);
                }
            }
            entries = map;
        }
        return entries.get(paraId.toUpperCase(Locale.ROOT));
    }


    /**
     * Adds an entry that gives the comment whose last paragraph has the given
     * {@code w14:paraId} the given durable id.
     */
    CTCommentId addCommentId(String paraId, String durableId) {
        if (ctCommentsIds == null) {
            throw new IllegalStateException(getPackagePart().getPartName() + " could not be parsed, so it cannot be changed");
        }
        CTCommentId entry = ctCommentsIds.addNewCommentId();
        entry.xsetParaId(XWPFCommentsExtended.hex(paraId));
        entry.xsetDurableId(XWPFCommentsExtended.hex(durableId));
        entries = null;
        return entry;
    }

    /**
     * Removes the entries for the given {@code w14:paraId}.
     *
     * @return the durable ids of the removed entries, in upper case
     */
    List<String> removeCommentId(String paraId) {
        List<String> durableIds = new ArrayList<>();
        if (paraId == null || ctCommentsIds == null) {
            return durableIds;
        }
        String key = paraId.toUpperCase(Locale.ROOT);
        CTCommentId[] array = ctCommentsIds.getCommentIdArray();
        for (int i = array.length - 1; i >= 0; i--) {
            if (key.equals(XWPFCommentsExtended.key(array[i].xgetParaId()))) {
                String durableId = XWPFCommentsExtended.key(array[i].xgetDurableId());
                if (durableId != null) {
                    durableIds.add(durableId);
                }
                ctCommentsIds.removeCommentId(i);
            }
        }
        entries = null;
        return durableIds;
    }
}
