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

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

import javax.xml.namespace.QName;

import org.apache.poi.ooxml.POIXMLDocument;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFtnEdn;

/**
 * What content that is about to be removed refers to: the relations of its part (pictures, charts, embedded
 * objects, the targets of hyperlinks) and the footnotes, endnotes and comments of the document.
 * <p>
 * The ids are collected from the xml of the content before it is removed. Afterwards {@link #release()}
 * removes the relations, parts, notes and comments that nothing left in the document refers to any more.
 * Otherwise they stay in the package and are written out with the document although the content is gone.
 * The removal methods of the document, paragraphs, tables, rows, cells, headers, footers, comments and notes
 * do this when asked to remove unused parts, see {@link XWPFDocument#removeBodyElement(int, boolean)}.
 */
final class XWPFRemovedContent {
    /** the kinds of relations that the content of a part can own */
    private static final Set<String> CONTENT_RELATIONS = new HashSet<>(Arrays.asList(
        PackageRelationshipTypes.IMAGE_PART,
        PackageRelationshipTypes.HYPERLINK_PART,
        XWPFRelation.CHART.getRelation(),
        POIXMLDocument.OLE_OBJECT_REL_TYPE,
        POIXMLDocument.PACK_OBJECT_REL_TYPE,
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/diagramData",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/diagramLayout",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/diagramQuickStyle",
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships/diagramColors",
        "http://schemas.microsoft.com/office/2007/relationships/diagramDrawing"));

    /** VML refers to a relationship with {@code o:relid} as well as with {@code r:id}. */
    private static final QName VML_OFFICE_RELID = new QName("urn:schemas-microsoft-com:office:office", "relid");

    private static final String WORD_NS = CTP.type.getName().getNamespaceURI();
    /** the id of a footnote, endnote or comment a reference or range marker refers to */
    private static final QName WORD_ID = new QName(WORD_NS, "id");

    private final POIXMLDocumentPart part;
    private final XWPFDocument document;
    private final Set<String> relIds = new LinkedHashSet<>();
    private final Set<BigInteger> footnoteIds = new HashSet<>();
    private final Set<BigInteger> endnoteIds = new HashSet<>();
    private final Set<BigInteger> commentIds = new HashSet<>();

    private XWPFRemovedContent(POIXMLDocumentPart part, XWPFDocument document) {
        this.part = part;
        this.document = document;
    }

    /**
     * @param body              the body the content is removed from
     * @param removeUnusedParts whether the relations, parts, notes and comments only the content used are to be removed
     * @return where to collect the ids of the content before it is removed, or {@code null} if nothing is to be
     * removed: it wasn't asked for, the body isn't in a package, or the package was opened read-only
     */
    static XWPFRemovedContent of(IBody body, boolean removeUnusedParts) {
        if (!removeUnusedParts || body == null) {
            return null;
        }
        POIXMLDocumentPart part = body.getPart();
        if (part == null || part.getPackagePart() == null
                || part.getPackagePart().getPackage().getPackageAccess() == PackageAccess.READ) {
            return null;
        }
        return new XWPFRemovedContent(part, body.getXWPFDocument());
    }

    /**
     * Collects what the content refers to, before it is removed
     *
     * @param xml the xml of the content, e.g. a paragraph, a table row or a run
     */
    void collect(XmlObject xml) {
        walk(xml, true);
    }

    boolean isEmpty() {
        return relIds.isEmpty() && footnoteIds.isEmpty() && endnoteIds.isEmpty() && commentIds.isEmpty();
    }

    /**
     * @return whether the removed content referred to the relationship and the content left in the part doesn't
     */
    boolean hasRelationId(String relId) {
        return relIds.contains(relId);
    }

    /**
     * Goes through the xml, collecting the ids it refers to, or else removing them from the collected ones
     * so that only the ids the xml doesn't refer to are left
     */
    private void walk(XmlObject xml, boolean collect) {
        if (xml == null) {
            return;
        }
        try (XmlCursor cursor = xml.newCursor();
             XmlCursor end = xml.newCursor()) {
            end.toEndToken();
            while ((collect || !isEmpty()) && cursor.toNextToken() != XmlCursor.TokenType.NONE
                    && !cursor.isAtSamePositionAs(end)) {
                if (cursor.isAttr()) {
                    if (isRelationshipIdAttribute(cursor.getName())) {
                        String id = cursor.getTextValue();
                        if (id != null && !id.isEmpty()) {
                            if (collect) {
                                relIds.add(id);
                            } else {
                                relIds.remove(id);
                            }
                        }
                    }
                } else if (cursor.isStart()) {
                    Set<BigInteger> ids = noteIds(cursor.getName());
                    if (ids != null) {
                        BigInteger id = parseId(cursor.getAttributeText(WORD_ID));
                        if (id != null) {
                            if (collect) {
                                ids.add(id);
                            } else {
                                ids.remove(id);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isRelationshipIdAttribute(QName name) {
        return name != null && (PackageRelationshipTypes.CORE_PROPERTIES_ECMA376_NS.equals(name.getNamespaceURI())
                || VML_OFFICE_RELID.equals(name));
    }

    /**
     * @return the ids the element with the name refers to, if it is a reference to a footnote, an endnote
     * or a comment, or {@code null} otherwise
     */
    private Set<BigInteger> noteIds(QName name) {
        if (name == null || !WORD_NS.equals(name.getNamespaceURI())) {
            return null;
        }
        switch (name.getLocalPart()) {
            case "footnoteReference":
                return footnoteIds;
            case "endnoteReference":
                return endnoteIds;
            case "commentReference":
            case "commentRangeStart":
            case "commentRangeEnd":
                return commentIds;
            default:
                return null;
        }
    }

    private static BigInteger parseId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return new BigInteger(id.trim());
        } catch (NumberFormatException e) {
            // not the id of a note or comment, so there is nothing to release
            return null;
        }
    }

    /**
     * Releases what the removed content referred to, unless the content left in the document still does:
     * the relations of the part, with their parts when nothing relates to them any more, and the footnotes,
     * endnotes and comments of the document, with what only they referred to.
     * <p>
     * Each part of the document is gone through at most once, and only as long as there is still
     * something to look for. The notes and comments that are removed are released in the same way,
     * all those of a part together, so the parts are gone through again once for the removed footnotes,
     * once for the endnotes and once for the comments, however many of them there are.
     */
    void release() {
        if (isEmpty()) {
            return;
        }
        if (part instanceof XWPFDocument doc) {
            doc.removeUnusedRelations(this);
        } else if (part instanceof XWPFHeaderFooter hdrFtr) {
            hdrFtr.removeUnusedRelations(this);
        } else if (part instanceof XWPFComments comments) {
            comments.removeUnusedRelations(this);
        } else if (part instanceof XWPFFootnotes footnotes) {
            footnotes.removeUnusedRelations(this);
        } else if (part instanceof XWPFEndnotes endnotes) {
            endnotes.removeUnusedRelations(this);
        } else {
            // the content of the part isn't known, so it can't be told what is still used
            return;
        }
        removeUnusedNotes();
    }

    /**
     * Removes the relations of the part the removed content used and the content left in the part doesn't,
     * if they are of the kinds content owns, and their parts when nothing relates to them any more.
     * <p>
     * Called by the part the content was removed from, see {@link #release()}.
     *
     * @param root                        the xml of the part, holding the content that is left
     * @param removeRelationAndUnusedPart {@link POIXMLDocumentPart#removeRelationAndUnusedPart(String)}
     *                                    of the part, which is protected
     * @return the document parts the part doesn't relate to any more, to be dropped from the lists the part keeps
     */
    List<POIXMLDocumentPart> removeUnusedRelations(XmlObject root, Predicate<String> removeRelationAndUnusedPart) {
        walk(root, false);
        if (relIds.isEmpty()) {
            return Collections.emptyList();
        }
        PackagePart packagePart = part.getPackagePart();
        List<String> partRelIds = new ArrayList<>();
        // relations without a document part, such as hyperlinks, go first, so that a part
        // only one of them targeted is no longer counted as used when the parts are removed
        for (String id : relIds) {
            PackageRelationship rel = packagePart.getRelationship(id);
            if (rel == null || !CONTENT_RELATIONS.contains(rel.getRelationshipType())) {
                continue;
            }
            if (part.getRelationPartById(id) != null) {
                partRelIds.add(id);
                continue;
            }
            if (rel.getTargetMode() == TargetMode.INTERNAL
                    && !PackageRelationshipTypes.HYPERLINK_PART.equals(rel.getRelationshipType())) {
                // a part without a document part, e.g. a chart that was skipped when the document was read
                partRelIds.add(id);
                continue;
            }
            if (!part.removeReferenceRelationship(id)) {
                packagePart.removeRelationship(id);
            }
        }

        List<POIXMLDocumentPart> unrelated = new ArrayList<>();
        for (String id : partRelIds) {
            POIXMLDocumentPart target = part.getRelationById(id);
            removeRelationAndUnusedPart.test(id);
            if (target != null && part.getRelationId(target) == null) {
                unrelated.add(target);
            }
        }
        if (!partRelIds.isEmpty() && document != null) {
            document.forgetRemovedPackagePictures();
        }
        return unrelated;
    }

    /**
     * Removes the footnotes, endnotes and comments the removed content referred to and nothing left in the
     * document does, together with what only they referred to. The separators and continuation notices
     * of the footnotes and endnotes stay, whatever refers to them.
     */
    private void removeUnusedNotes() {
        if (document == null || (footnoteIds.isEmpty() && endnoteIds.isEmpty() && commentIds.isEmpty())) {
            return;
        }
        // the relations were dealt with, only the notes and comments are still looked for
        relIds.clear();
        // the part the content was removed from has been gone through already
        XWPFFootnotes footnotes = document.footnotes;
        XWPFEndnotes endnotes = document.endnotes;
        XWPFComments comments = document.getDocComments();
        if (document != part) {
            walk(document.getDocument(), false);
        }
        for (XWPFHeader header : document.getHeaderList()) {
            if (header != part) {
                walk(header._getHdrFtr(), false);
            }
        }
        for (XWPFFooter footer : document.getFooterList()) {
            if (footer != part) {
                walk(footer._getHdrFtr(), false);
            }
        }
        if (footnotes != null && footnotes != part) {
            walk(footnotes.ctFootnotes, false);
        }
        if (endnotes != null && endnotes != part) {
            walk(endnotes.ctEndnotes, false);
        }
        if (comments != null && comments != part) {
            walk(comments.getCtComments(), false);
        }

        // the notes and comments of a part are removed together and released once, so that
        // the parts are gone through once for all of them and not once for each
        if (footnotes != null && !footnoteIds.isEmpty()) {
            removeNotes(footnotes.listFootnote, footnoteIds, footnotes::removeFootnote);
        }
        if (endnotes != null && !endnoteIds.isEmpty()) {
            removeNotes(endnotes.listFootnote, endnoteIds, endnotes::removeEndnote);
        }
        if (comments != null && !commentIds.isEmpty()) {
            removeComments(comments, commentIds);
        }
    }

    /**
     * Removes the notes with the ids, and then releases what only they referred to
     *
     * @param notes  the notes of the part
     * @param ids    the ids of the notes nothing refers to any more
     * @param remove removes the note at a position from the part, without releasing anything
     */
    private static void removeNotes(List<XWPFAbstractFootnoteEndnote> notes, Set<BigInteger> ids, IntPredicate remove) {
        XWPFRemovedContent removed = null;
        // from the end, so that the positions of the notes still to look at don't change
        for (int pos = notes.size() - 1; pos >= 0; pos--) {
            XWPFAbstractFootnoteEndnote note = notes.get(pos);
            if (!isNormalNote(note) || !ids.contains(note.getId())) {
                continue;
            }
            if (removed == null) {
                removed = of(note, true);
            }
            if (removed != null) {
                removed.collect(note.getCTFtnEdn());
            }
            remove.test(pos);
        }
        if (removed != null) {
            removed.release();
        }
    }

    /**
     * @return whether the note is one a reference in the text can stand for. The separators and continuation
     * notices are notes too, but they belong to the document, so they are never removed with content.
     */
    private static boolean isNormalNote(XWPFAbstractFootnoteEndnote note) {
        STFtnEdn.Enum type = note.getCTFtnEdn().getType();
        return type == null || type == STFtnEdn.NORMAL;
    }

    /**
     * Removes the comments with the ids, and then releases what only they referred to
     */
    private static void removeComments(XWPFComments comments, Set<BigInteger> ids) {
        Set<String> commentIds = new HashSet<>();
        for (BigInteger id : ids) {
            commentIds.add(id.toString());
        }
        XWPFRemovedContent removed = null;
        List<XWPFComment> list = comments.getComments();
        // from the end, so that the positions of the comments still to look at don't change
        for (int pos = list.size() - 1; pos >= 0; pos--) {
            XWPFComment comment = list.get(pos);
            if (!commentIds.contains(comment.getId())) {
                continue;
            }
            if (removed == null) {
                removed = of(comment, true);
            }
            if (removed != null) {
                removed.collect(comment.getCtComment());
            }
            comments.removeComment(pos);
        }
        if (removed != null) {
            removed.release();
        }
    }
}
