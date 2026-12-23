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

import java.time.LocalDateTime;
import java.util.List;

import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTPerson;
import com.microsoft.schemas.office.spreadsheetml.x2018.threadedcomments.CTThreadedComment;
import org.apache.poi.common.usermodel.ThreadedComment;
import org.apache.poi.ooxml.util.POIXMLDateTimes;
import org.apache.poi.ss.util.CellAddress;

/**
 * A threaded comment of a sheet: a comment as Excel 365 shows it, which starts a thread at
 * a cell or is a reply in one.
 *
 * @see XSSFThreadedComments
 * @since 6.1.0
 */
public class XSSFThreadedComment implements ThreadedComment {
    private final XSSFThreadedComments comments;
    private final CTThreadedComment ctComment;

    XSSFThreadedComment(XSSFThreadedComments comments, CTThreadedComment ctComment) {
        this.comments = comments;
        this.ctComment = ctComment;
    }

    /**
     * @return the underlying XML bean
     */
    public CTThreadedComment getCTThreadedComment() {
        return ctComment;
    }

    /**
     * @return the part the comment is in
     */
    public XSSFThreadedComments getThreadedComments() {
        return comments;
    }

    /**
     * @return the id of the comment, a GUID in braces
     */
    @Override
    public String getId() {
        return ctComment.getId();
    }

    /**
     * Gets the cell the comment is at. A reply that does not name a cell is at the cell
     * of the comment it replies to.
     *
     * @return the address of the cell, or {@code null} if the workbook does not have it
     */
    public CellAddress getAddress() {
        String ref = ctComment.getRef();
        if (ref == null) {
            XSSFThreadedComment parent = getParent();
            ref = parent == null ? null : parent.ctComment.getRef();
        }
        return ref == null ? null : new CellAddress(ref);
    }

    /**
     * @return the text of the comment, or {@code null} if it has none
     */
    @Override
    public String getText() {
        return ctComment.getText();
    }

    /**
     * @return the date of the comment as the workbook has it, which is without a time zone
     *         when Excel wrote it, or {@code null} if it has none
     */
    @Override
    public LocalDateTime getLocalDateTime() {
        return POIXMLDateTimes.toLocalDateTime(ctComment.xgetDT());
    }

    /**
     * @return the id of the person who wrote the comment, a GUID in braces
     * @see XSSFPersons#getPerson(String)
     */
    public String getPersonId() {
        return ctComment.getPersonId();
    }

    /**
     * Gets the person who wrote the comment from the persons part of the workbook.
     *
     * @return the person, or {@code null} if the workbook does not have it
     * @see XSSFWorkbook#getPersons()
     */
    public CTPerson getPerson() {
        XSSFSheet sheet = comments.getSheet();
        XSSFPersons persons = sheet == null ? null : sheet.getWorkbook().getPersons();
        return persons == null ? null : persons.getPerson(getPersonId());
    }

    /**
     * @return the name of the person who wrote the comment, or {@code null} if the workbook
     *         does not have it
     * @see #getPerson()
     */
    @Override
    public String getAuthor() {
        CTPerson person = getPerson();
        return person == null ? null : person.getDisplayName();
    }

    /**
     * @return the id of the comment this comment replies to, or {@code null} if it starts a thread
     */
    public String getParentId() {
        return ctComment.isSetParentId() ? ctComment.getParentId() : null;
    }

    /**
     * @return whether the comment is a reply to another comment
     */
    @Override
    public boolean isReply() {
        return ctComment.isSetParentId();
    }

    /**
     * @return the comment this comment replies to, or {@code null} if it starts a thread or
     *         the sheet does not have that comment
     */
    @Override
    public XSSFThreadedComment getParent() {
        XSSFThreadedComment parent = comments.getCommentById(getParentId());
        return parent == this ? null : parent;
    }

    /**
     * @return the replies to this comment in the order of the part, not modifiable, empty if
     *         there are none
     */
    @Override
    public List<XSSFThreadedComment> getReplies() {
        return comments.getReplies(this);
    }

    /**
     * Whether the thread of the comment is resolved. Excel marks the comment that starts the
     * thread, so a reply is resolved if the comment it replies to is.
     *
     * @return whether the thread is resolved
     */
    @Override
    public boolean isResolved() {
        if (ctComment.isSetDone() && ctComment.getDone()) {
            return true;
        }
        XSSFThreadedComment parent = getParent();
        return parent != null && parent.ctComment.isSetDone() && parent.ctComment.getDone();
    }
}
