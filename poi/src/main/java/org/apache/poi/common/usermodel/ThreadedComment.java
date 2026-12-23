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
package org.apache.poi.common.usermodel;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A comment of a document that can be replied to and resolved, whatever the kind of document:
 * what the comments of a Word document, the threaded comments of an Excel workbook and the
 * modern comments of a PowerPoint presentation have in common. It lets code that only lists or
 * extracts comment threads be written once.
 * <p>
 * A thread is a comment that is not a reply, with its {@link #getReplies() replies}.
 *
 * @since 6.1.0
 */
public interface ThreadedComment {

    /**
     * @return the id of the comment in its document, or {@code null} if it has none
     */
    String getId();

    /**
     * @return the name of the author of the comment, or {@code null} if the document does not
     *         have it
     */
    String getAuthor();

    /**
     * @return the text of the comment
     */
    String getText();

    /**
     * @return the date and time of the comment as the document has it, without the offset
     *         from UTC if it is written with one, or {@code null} if the comment has none.
     *         Which time zone it is in depends on the kind of document, see the implementing
     *         class.
     */
    LocalDateTime getLocalDateTime();

    /**
     * @return whether the comment is a reply to another comment
     */
    boolean isReply();

    /**
     * @return the comment this comment replies to, or {@code null} if it starts a thread or the
     *         document does not have the comment replied to
     */
    ThreadedComment getParent();

    /**
     * @return the replies to this comment, not modifiable, empty if there are none
     */
    List<? extends ThreadedComment> getReplies();

    /**
     * @return whether the comment, or the thread it is in, is marked as resolved
     */
    boolean isResolved();
}
