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

package org.apache.poi.xssf.usermodel;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.xml.namespace.QName;

import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTThreadedComment;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTThreadedComments;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.ThreadedCommentsDocument;
import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.ss.util.CellAddress;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;

/**
 * The threaded comments part of a sheet ({@code xl/threadedComments/threadedComment1.xml}):
 * the comments of the sheet as Excel 365 shows them, with their replies, their authors and
 * whether they are resolved.
 * <p>
 * A workbook with threaded comments has a comment of the older kind for each thread as well,
 * for the applications that do not know threaded comments. Its text says that it stands for
 * a threaded comment, and gives the text of the thread. That comment is the one
 * {@link XSSFSheet#getCellComment(CellAddress)} returns.
 * <p>
 * A part that cannot be parsed is logged and left as it is: it has no comments, and saving the
 * workbook writes it back unchanged.
 *
 * @see XSSFSheet#getThreadedComments()
 * @since 6.1.0
 */
public class XSSFThreadedComments extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSSFThreadedComments.class);

    private CTThreadedComments ctThreadedComments;
    private XSSFSheet sheet;
    /**
     * The comments, their ids in upper case and their replies, or {@code null} if they have to
     * be collected again
     */
    private List<XSSFThreadedComment> comments;
    private Map<String, XSSFThreadedComment> commentsById;
    private Map<XSSFThreadedComment, List<XSSFThreadedComment>> replies;

    /**
     * Construct an empty part for a new sheet.
     */
    public XSSFThreadedComments() {
        ctThreadedComments = CTThreadedComments.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    public XSSFThreadedComments(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            ctThreadedComments = ThreadedCommentsDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getThreadedComments();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", part.getPartName());
        }
    }

    @Override
    protected void commit() throws IOException {
        if (ctThreadedComments == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTThreadedComments.type.getName().getNamespaceURI(), "ThreadedComments"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            ctThreadedComments.save(out, xmlOptions);
        }
    }

    /**
     * Gets the underlying XML bean of the part. The comments are collected again after
     * this is called, as the bean can be used to change them.
     *
     * @return the XML bean, or {@code null} if the part could not be parsed
     */
    public CTThreadedComments getCTThreadedComments() {
        comments = null;
        return ctThreadedComments;
    }

    /**
     * @return the sheet the comments are on, or {@code null} if the part is not read from a sheet
     */
    public XSSFSheet getSheet() {
        return sheet;
    }

    void setSheet(XSSFSheet sheet) {
        this.sheet = sheet;
    }

    /**
     * Gets all the comments of the sheet in the order of the part: the comments that start
     * a thread and the replies.
     *
     * @return the comments, not modifiable
     */
    public List<XSSFThreadedComment> getComments() {
        collect();
        return comments;
    }

    /**
     * Gets a comment by id. The first comment is returned if several have the id.
     *
     * @param id the id of the comment, a GUID in braces; the case of the letters does not matter
     * @return the comment, or {@code null} if there is none
     */
    public XSSFThreadedComment getCommentById(String id) {
        if (id == null) {
            return null;
        }
        collect();
        return commentsById.get(id.toUpperCase(Locale.ROOT));
    }

    /**
     * Gets the comment that starts the thread of a cell.
     *
     * @param address the address of the cell
     * @return the first comment at the cell that is not a reply, or {@code null} if there is none
     * @see XSSFThreadedComment#getReplies()
     */
    public XSSFThreadedComment getComment(CellAddress address) {
        for (XSSFThreadedComment comment : getComments()) {
            if (!comment.isReply() && address.equals(comment.getAddress())) {
                return comment;
            }
        }
        return null;
    }

    List<XSSFThreadedComment> getReplies(XSSFThreadedComment comment) {
        collect();
        List<XSSFThreadedComment> list = replies.get(comment);
        return list == null ? Collections.emptyList() : list;
    }

    private void collect() {
        if (comments != null) {
            return;
        }
        List<XSSFThreadedComment> list = new ArrayList<>();
        Map<String, XSSFThreadedComment> byId = new HashMap<>();
        if (ctThreadedComments != null) {
            for (CTThreadedComment ct : ctThreadedComments.getThreadedCommentArray()) {
                XSSFThreadedComment comment = new XSSFThreadedComment(this, ct);
                list.add(comment);
                if (comment.getId() != null) {
                    byId.putIfAbsent(comment.getId().toUpperCase(Locale.ROOT), comment);
                }
            }
        }
        Map<XSSFThreadedComment, List<XSSFThreadedComment>> byParent = new HashMap<>();
        for (XSSFThreadedComment comment : list) {
            String parentId = comment.getParentId();
            XSSFThreadedComment parent = parentId == null ? null : byId.get(parentId.toUpperCase(Locale.ROOT));
            if (parent != null && parent != comment) {
                byParent.computeIfAbsent(parent, k -> new ArrayList<>()).add(comment);
            }
        }
        byParent.replaceAll((k, v) -> Collections.unmodifiableList(v));
        commentsById = byId;
        replies = byParent;
        comments = Collections.unmodifiableList(list);
    }
}
