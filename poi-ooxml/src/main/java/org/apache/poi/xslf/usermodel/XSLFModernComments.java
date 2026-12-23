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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTAuthor;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTComment;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentList;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CTCommentReply;
import com.microsoft.schemas.office.powerpoint.x2018.x8.main.CmLstDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlCursor.TokenType;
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

    private static final QName SLIDE_MONIKER = new QName(XSLFModernComment.NS_COMMAND, "sldMk");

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
     * @param ppt the presentation, which has the authors
     * @return the comments, not modifiable
     * @see XSLFModernComment#getReplies()
     */
    List<XSLFModernComment> getComments(XMLSlideShow ppt) {
        return getComments(ppt, null);
    }

    /**
     * @param slide the slide of the part, which has the shapes that comments are on
     */
    List<XSLFModernComment> getComments(XMLSlideShow ppt, XSLFSlide slide) {
        if (ctCommentList == null) {
            return Collections.emptyList();
        }
        List<XSLFModernComment> comments = new ArrayList<>();
        for (CTComment comment : ctCommentList.getCmArray()) {
            comments.add(new XSLFModernComment(comment, ppt, slide));
        }
        return Collections.unmodifiableList(comments);
    }

    /**
     * Removes a comment with its replies, or a reply
     *
     * @return whether it was a comment of this part, or a reply to one
     */
    boolean remove(XSLFModernComment remove) {
        if (ctCommentList == null || remove == null) {
            return false;
        }
        CTComment[] all = ctCommentList.getCmArray();
        if (remove.isReply()) {
            for (CTComment cm : all) {
                if (cm == remove.getParent().getCTComment()) {
                    return remove.getParent().removeReply(remove);
                }
            }
            return false;
        }
        for (int i = 0; i < all.length; i++) {
            if (all[i] == remove.getCTComment()) {
                ctCommentList.removeCm(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Adds a copy of a comment of another slide, with its replies. The copies have new ids,
     * and are on the slide of this part where the comment was on its slide. An author that
     * the presentation does not have is copied to it.
     *
     * @param src the comment that starts a thread
     * @param srcPart the part the comment is in
     * @param ppt the presentation of this part
     * @param slideId the id the presentation has for the slide of this part
     * @param creationId the id the slide of this part itself has, 0 if it has none
     */
    void importComment(XSLFModernComment src, XSLFModernComments srcPart, XMLSlideShow srcPpt, XMLSlideShow ppt,
            long slideId, long creationId) {
        if (ctCommentList == null) {
            throw new IllegalStateException("The comments of the slide could not be read, so none can be added");
        }
        CTComment cm = ctCommentList.addNewCm();
        cm.set(src.getCTComment());
        cm.setId(XSLFAuthors.newId());
        importAuthor(cm.getAuthorId(), srcPpt, ppt);
        if (cm.isSetReplyLst()) {
            for (CTCommentReply reply : cm.getReplyLst().getReplyArray()) {
                reply.setId(XSLFAuthors.newId());
                importAuthor(reply.getAuthorId(), srcPpt, ppt);
            }
        }
        Map<String, String> relIds = new HashMap<>();
        try (XmlCursor cursor = cm.newCursor()) {
            cursor.push();
            for (TokenType token = cursor.toNextToken(); token != TokenType.NONE && token != TokenType.ENDDOC;
                    token = cursor.toNextToken()) {
                if (token == TokenType.START && SLIDE_MONIKER.equals(cursor.getName())) {
                    // the slide the comment is on, or has a shape or text that the comment is on
                    cursor.setAttributeText(new QName("cId"), Long.toString(creationId));
                    cursor.setAttributeText(new QName("sldId"), Long.toString(slideId));
                } else if (token == TokenType.ATTR
                        && PackageRelationshipTypes.CORE_PROPERTIES_ECMA376_NS.equals(cursor.getName().getNamespaceURI())) {
                    // such as a link in the text
                    String id = relIds.computeIfAbsent(cursor.getTextValue(), i -> importRelationship(srcPart, i));
                    cursor.setTextValue(id);
                }
            }
            cursor.pop();
        }
    }

    private static void importAuthor(String id, XMLSlideShow srcPpt, XMLSlideShow ppt) {
        CTAuthor author = srcPpt.getAuthors() == null ? null : srcPpt.getAuthors().getAuthor(id);
        if (author != null && srcPpt != ppt) {
            ppt.createAuthors().importAuthor(author);
        }
    }

    /**
     * @return the id of a relationship of this part to what a relationship of another comments
     *         part is to, empty if there is nothing that can be referred to
     */
    private String importRelationship(XSLFModernComments srcPart, String id) {
        PackageRelationship rel = srcPart.getPackagePart().getRelationship(id);
        if (rel == null || rel.getTargetMode() != TargetMode.EXTERNAL) {
            LOG.atWarn().log("The relationship {} of {} is not copied", id, srcPart.getPackagePart().getPartName());
            return "";
        }
        return getPackagePart().addExternalRelationship(
                rel.getTargetURI().toString(), rel.getRelationshipType()).getId();
    }
}
