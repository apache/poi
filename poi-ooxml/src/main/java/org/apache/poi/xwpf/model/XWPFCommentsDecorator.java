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
package org.apache.poi.xwpf.model;

import java.math.BigInteger;

import org.apache.poi.xwpf.usermodel.XWPFComment;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTMarkupRange;

/**
 * Decorator class for XWPFParagraph allowing to add comments
 * found in paragraph to its text.
 * <p>
 * A comment is added as "Comment by" its author, and a comment that replies to another one
 * as "Reply by" its author. The author of a comment in a resolved thread is followed by
 * "(resolved)". Both are known only if the document has a comments extended part, see
 * {@link XWPFComment#getParentComment()} and {@link XWPFComment#isResolved()}.
 */
public class XWPFCommentsDecorator extends XWPFParagraphDecorator {
    private StringBuilder commentText;

    public XWPFCommentsDecorator(XWPFParagraphDecorator nextDecorator) {
        this(nextDecorator.paragraph, nextDecorator);
    }

    public XWPFCommentsDecorator(XWPFParagraph paragraph, XWPFParagraphDecorator nextDecorator) {
        super(paragraph, nextDecorator);

        XWPFComment comment;
        commentText = new StringBuilder(64);

        for (CTMarkupRange anchor : paragraph.getCTP().getCommentRangeStartArray()) {
            BigInteger id = anchor.getId();
            if (id != null &&
                    (comment = paragraph.getDocument().getCommentByID(id.toString())) != null) {
                XWPFComment parent = comment.getParentComment();
                commentText.append(parent == null ? "\tComment by " : "\tReply by ")
                    .append(comment.getAuthor());
                if (comment.isResolved() || (parent != null && parent.isResolved())) {
                    commentText.append(" (resolved)");
                }
                commentText.append(": ")
                    .append(comment.getText());
            }
        }
    }

    public String getCommentText() {
        return commentText.toString();
    }

    public String getText() {
        return super.getText() + commentText;
    }
}
