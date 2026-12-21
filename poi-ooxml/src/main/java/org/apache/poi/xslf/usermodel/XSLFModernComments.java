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

package org.apache.poi.xslf.usermodel;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTComment;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentList;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CmLstDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;

/**
 * A modern comments part of a slide ({@code ppt/comments/modernComment_100_0.xml}): the
 * comments of the slide as PowerPoint 365 writes them, with their replies and whether they are
 * resolved. A presentation has either these or the comments of the older kind, which are in
 * {@link XSLFComments}.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no comments, and saving the
 * presentation writes it back unchanged.
 *
 * @see XSLFSlide#getModernComments()
 * @since 6.1.0
 */
public class XSLFModernComments extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSLFModernComments.class);

    private CTCommentList ctCommentList;

    /**
     * Construct an empty part for a new slide.
     */
    XSLFModernComments() {
        ctCommentList = CTCommentList.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    XSLFModernComments(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            ctCommentList = CmLstDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getCmLst();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", part.getPartName());
        }
    }

    @Override
    protected void commit() throws IOException {
        if (ctCommentList == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTCommentList.type.getName().getNamespaceURI(), "cmLst"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctCommentList.save(out, xmlOptions);
        }
    }

    /**
     * @return the underlying XML bean, or {@code null} if the part could not be parsed
     */
    public CTCommentList getCTCommentList() {
        return ctCommentList;
    }

    /**
     * Gets the comments of the part, without their replies.
     *
     * @param authors the authors part of the presentation, or {@code null} if it has none
     * @return the comments, not modifiable
     * @see XSLFModernComment#getReplies()
     */
    List<XSLFModernComment> getComments(XSLFAuthors authors) {
        if (ctCommentList == null) {
            return Collections.emptyList();
        }
        List<XSLFModernComment> comments = new ArrayList<>();
        for (CTComment comment : ctCommentList.getCmArray()) {
            comments.add(new XSLFModernComment(comment, authors));
        }
        return Collections.unmodifiableList(comments);
    }
}
