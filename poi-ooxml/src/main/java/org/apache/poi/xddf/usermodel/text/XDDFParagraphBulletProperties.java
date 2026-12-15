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

package org.apache.poi.xddf.usermodel.text;

import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextAutonumberBullet;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBlipBullet;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharBullet;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextNoBullet;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextParagraphProperties;

@Beta
public class XDDFParagraphBulletProperties {
    private CTTextParagraphProperties props;

    @Internal
    protected XDDFParagraphBulletProperties(CTTextParagraphProperties properties) {
        this.props = properties;
    }

    /**
     * @since 6.1.0
     */
    public XDDFBulletStyleAutoNumbered getOrCreateAutoNumbered() {
        return new XDDFBulletStyleAutoNumbered(props.isSetBuAutoNum() ? props.getBuAutoNum() : props.addNewBuAutoNum());
    }

    public XDDFBulletStyle getBulletStyle() {
      if (props.isSetBuAutoNum()) {
          return new XDDFBulletStyleAutoNumbered(props.getBuAutoNum());
      } else if (props.isSetBuBlip()) {
          return new XDDFBulletStylePicture(props.getBuBlip());
      } else if (props.isSetBuChar()) {
          return new XDDFBulletStyleCharacter(props.getBuChar());
      } else if (props.isSetBuNone()) {
          return new XDDFBulletStyleNone(props.getBuNone());
      } else {
          return null;
      }
    }

    public void setBulletStyle(XDDFBulletStyle style) {
        // copy before unsetting: the unset disconnects the object if it is the current style
        CTTextAutonumberBullet autoNum = null;
        CTTextBlipBullet blip = null;
        CTTextCharBullet character = null;
        CTTextNoBullet none = null;
        if (style instanceof XDDFBulletStyleAutoNumbered xstyle) {
            autoNum = (CTTextAutonumberBullet) xstyle.getXmlObject().copy();
        } else if (style instanceof XDDFBulletStyleCharacter xstyle) {
            character = (CTTextCharBullet) xstyle.getXmlObject().copy();
        } else if (style instanceof XDDFBulletStyleNone xstyle) {
            none = (CTTextNoBullet) xstyle.getXmlObject().copy();
        } else if (style instanceof XDDFBulletStylePicture xstyle) {
            blip = (CTTextBlipBullet) xstyle.getXmlObject().copy();
        }

        if (props.isSetBuAutoNum()) {
            props.unsetBuAutoNum();
        }
        if (props.isSetBuBlip()) {
            props.unsetBuBlip();
        }
        if (props.isSetBuChar()) {
            props.unsetBuChar();
        }
        if (props.isSetBuNone()) {
            props.unsetBuNone();
        }

        if (autoNum != null) {
            props.setBuAutoNum(autoNum);
        } else if (character != null) {
            props.setBuChar(character);
        } else if (none != null) {
            props.setBuNone(none);
        } else if (blip != null) {
            props.setBuBlip(blip);
        }
    }

    public XDDFColor getBulletColor() {
        if (props.isSetBuClr()) {
            return XDDFColor.forColorContainer(props.getBuClr());
        } else {
            return null;
        }
    }

    public void setBulletColor(XDDFColor color) {
        if (props.isSetBuClrTx()) {
            props.unsetBuClrTx();
        }
        if (color == null) {
            if (props.isSetBuClr()) {
                props.unsetBuClr();
            }
        } else {
            props.setBuClr(color.getColorContainer());
        }
    }

    public void setBulletColorFollowText() {
        if (props.isSetBuClr()) {
            props.unsetBuClr();
        }
        if (props.isSetBuClrTx()) {
            // nothing to do: already set
        } else {
            props.addNewBuClrTx();
        }
    }

    public XDDFFont getBulletFont() {
        if (props.isSetBuFont()) {
            return new XDDFFont(FontGroup.SYMBOL, props.getBuFont());
        } else {
            return null;
        }
    }

    public void setBulletFont(XDDFFont font) {
        if (props.isSetBuFontTx()) {
            props.unsetBuFontTx();
        }
        if (font == null) {
            if (props.isSetBuFont()) {
                props.unsetBuFont();
            }
        } else {
            props.setBuFont(font.getXmlObject());
        }
    }

    public void setBulletFontFollowText() {
        if (props.isSetBuFont()) {
            props.unsetBuFont();
        }
        if (props.isSetBuFontTx()) {
            // nothing to do: already set
        } else {
            props.addNewBuFontTx();
        }
    }

    public XDDFBulletSize getBulletSize() {
      if (props.isSetBuSzPct()) {
          return new XDDFBulletSizePercent(props.getBuSzPct(), null);
      } else if (props.isSetBuSzPts()) {
          return new XDDFBulletSizePoints(props.getBuSzPts());
      } else if (props.isSetBuSzTx()) {
          return new XDDFBulletSizeFollowText(props.getBuSzTx());
      } else {
          return null;
      }
    }

    public void setBulletSize(XDDFBulletSize size) {
        if (props.isSetBuSzPct()) {
            props.unsetBuSzPct();
        }
        if (props.isSetBuSzPts()) {
            props.unsetBuSzPts();
        }
        if (props.isSetBuSzTx()) {
            props.unsetBuSzTx();
        }
        if (size != null) {
            if (size instanceof XDDFBulletSizeFollowText xsize) {
                props.setBuSzTx(xsize.getXmlObject());
            } else if (size instanceof XDDFBulletSizePercent xsize) {
                props.setBuSzPct(xsize.getXmlObject());
            } else if (size instanceof XDDFBulletSizePoints xsize) {
                props.setBuSzPts(xsize.getXmlObject());
            }
        }
    }

    public void clearAll() {
        if (props.isSetBuAutoNum()) {
            props.unsetBuAutoNum();
        }
        if (props.isSetBuBlip()) {
            props.unsetBuBlip();
        }
        if (props.isSetBuChar()) {
            props.unsetBuChar();
        }
        if (props.isSetBuNone()) {
            props.unsetBuNone();
        }
        if (props.isSetBuClr()) {
            props.unsetBuClr();
        }
        if (props.isSetBuClrTx()) {
            props.unsetBuClrTx();
        }
        if (props.isSetBuFont()) {
            props.unsetBuFont();
        }
        if (props.isSetBuFontTx()) {
            props.unsetBuFontTx();
        }
        if (props.isSetBuSzPct()) {
            props.unsetBuSzPct();
        }
        if (props.isSetBuSzPts()) {
            props.unsetBuSzPts();
        }
        if (props.isSetBuSzTx()) {
            props.unsetBuSzTx();
        }
    }

    public CTTextParagraphProperties getXmlObject() {
        return props;
    }
}
