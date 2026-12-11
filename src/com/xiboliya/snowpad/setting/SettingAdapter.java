/**
 * Copyright (C) 2014 冰原
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package com.xiboliya.snowpad.setting;

import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.xiboliya.snowpad.common.CharEncoding;
import com.xiboliya.snowpad.common.ColorStyle;
import com.xiboliya.snowpad.common.LineSeparator;
import com.xiboliya.snowpad.common.FileHistoryBean;
import com.xiboliya.snowpad.common.SearchStyle;
import com.xiboliya.snowpad.util.Util;

/**
 * 用于解析和保存软件配置文件的工具类
 * 
 * @author 冰原
 * 
 */
public final class SettingAdapter {
  private Setting setting = null; // 软件参数配置类
  private URI uri = null; // XML配置文件的URI
  private File file = null; // XML配置文件

  /**
   * 带参数的构造方法
   * 
   * @param setting 软件参数配置类
   */
  public SettingAdapter(Setting setting) {
    this.setSetting(setting);
    this.initSettingFile();
  }

  /**
   * 初始化XML配置文件
   */
  private void initSettingFile() {
    String dir = SettingAdapter.class.getProtectionDomain().getCodeSource().getLocation().getPath();
    dir = new File(dir).getParent();
    dir = dir.replace(Util.FILE_SEPARATOR, "/"); // 将当前操作系统的文件分隔符统一替换为Unix/Linux风格，以避免在Windows系统下出现URI语法错误的问题。
    try {
      this.uri = new URI("file:///" + dir + "/" + Util.SETTING_XML); // 使用URI来构建文件，避免出现由于路径中存在空格或中文所导致的错误
    } catch (URISyntaxException x) {
      // x.printStackTrace();
    }
    this.file = new File(this.uri);
  }

  /**
   * 设置软件参数配置类
   * 
   * @param setting 软件参数配置类
   */
  public void setSetting(Setting setting) {
    this.setting = setting;
  }

  /**
   * 解析XML配置文件的方法
   */
  public void parse() {
    if (!this.file.exists()) {
      return;
    }
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    try {
      DocumentBuilder builder = factory.newDocumentBuilder();
      Document document = builder.parse(this.file);
      Element root = document.getDocumentElement();
      NodeList nodeList = root.getElementsByTagName("TextArea");
      parseTextArea(nodeList);
      nodeList = root.getElementsByTagName("FindReplace");
      parseFindReplace(nodeList);
      nodeList = root.getElementsByTagName("View");
      parseView(nodeList);
      nodeList = root.getElementsByTagName("FileChooser");
      parseFileChooser(nodeList);
      nodeList = root.getElementsByTagName("Favorites");
      parseFavorites(nodeList);
      nodeList = root.getElementsByTagName("Files");
      parseFiles(nodeList);
      nodeList = root.getElementsByTagName("Shortcuts");
      parseShortcuts(nodeList);
    } catch (Exception x) {
      // x.printStackTrace();
    }
  }

  /**
   * TextArea节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseTextArea(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        parseTextArea(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        String value = node.getTextContent().trim();
        if (!Util.isTextEmpty(value)) {
          boolean logic = false;
          if (value.equalsIgnoreCase("true")) {
            logic = true;
          }
          if (key.equalsIgnoreCase("isLineWrap")) {
            this.setting.isLineWrap = logic;
          } else if (key.equalsIgnoreCase("isWrapStyleWord")) {
            this.setting.isWrapStyleWord = logic;
          } else if (key.equalsIgnoreCase("autoIndent")) {
            this.setting.autoIndent = logic;
          } else if (key.equalsIgnoreCase("tabReplaceBySpace")) {
            this.setting.tabReplaceBySpace = logic;
          } else if (key.equalsIgnoreCase("tabSize")) {
            int size = this.getInt(value, Util.DEFAULT_TABSIZE);
            if (size < Util.MIN_TABSIZE || size > Util.MAX_TABSIZE) {
              size = Util.DEFAULT_TABSIZE;
            }
            this.setting.tabSize = size;
          } else if (key.equalsIgnoreCase("autoComplete")) {
            this.setting.autoComplete = logic;
          } else if (key.equalsIgnoreCase("defaultCharEncoding")) {
            this.setting.defaultCharEncoding = this.transferToCharEncoding(value);
          } else if (key.equalsIgnoreCase("defaultLineSeparator")) {
            this.setting.defaultLineSeparator = this.transferToLineSeparator(value);
          }
        }
      } else {
        if (node.getNodeName().equalsIgnoreCase("font")) {
          String strName = ((Element) node).getAttribute("name");
          String strStyle = ((Element) node).getAttribute("style");
          String strSize = ((Element) node).getAttribute("size");
          int style = this.getInt(strStyle, 0);
          if (style < 0 || style > 3) {
            style = Util.TEXT_FONT.getStyle();
          }
          int size = this.getInt(strSize, 0);
          if (size < Util.MIN_FONT_SIZE || size > Util.MAX_FONT_SIZE) {
            size = Util.TEXT_FONT.getSize();
          }
          this.setting.font = new Font(strName, style, size);
        } else if (node.getNodeName().equalsIgnoreCase("colorStyle")) {
          String[] arrFontColor = ((Element) node).getAttribute("fontColor").trim().split(",");
          String[] arrBackColor = ((Element) node).getAttribute("backColor").trim().split(",");
          String[] arrCaretColor = ((Element) node).getAttribute("caretColor").trim().split(",");
          String[] arrSelFontColor = ((Element) node).getAttribute("selFontColor").trim().split(",");
          String[] arrSelBackColor = ((Element) node).getAttribute("selBackColor").trim().split(",");
          String[] arrBracketBackColor = ((Element) node).getAttribute("bracketBackColor").trim().split(",");
          String[] arrLineBackColor = ((Element) node).getAttribute("lineBackColor").trim().split(",");
          String[] arrWordBackColor = ((Element) node).getAttribute("wordBackColor").trim().split(",");
          String[] arrMarkBackColor = ((Element) node).getAttribute("markBackColor").trim().split(",");
          String[] arrBookmarkColor = ((Element) node).getAttribute("bookmarkColor").trim().split(",");
          String[] arrLineNumberViewFontColor = ((Element) node).getAttribute("lineNumberViewFontColor").trim().split(",");
          String[] arrLineNumberViewBackColor = ((Element) node).getAttribute("lineNumberViewBackColor").trim().split(",");
          String[] arrHighlightColor1 = ((Element) node).getAttribute("highlightColor1").trim().split(",");
          String[] arrHighlightColor2 = ((Element) node).getAttribute("highlightColor2").trim().split(",");
          String[] arrHighlightColor3 = ((Element) node).getAttribute("highlightColor3").trim().split(",");
          String[] arrHighlightColor4 = ((Element) node).getAttribute("highlightColor4").trim().split(",");
          String[] arrHighlightColor5 = ((Element) node).getAttribute("highlightColor5").trim().split(",");
          Color fontColor = this.transferToColor(arrFontColor, this.setting.colorStyle.fontColor);
          Color backColor = this.transferToColor(arrBackColor, this.setting.colorStyle.backColor);
          Color caretColor = this.transferToColor(arrCaretColor, this.setting.colorStyle.caretColor);
          Color selFontColor = this.transferToColor(arrSelFontColor, this.setting.colorStyle.selFontColor);
          Color selBackColor = this.transferToColor(arrSelBackColor, this.setting.colorStyle.selBackColor);
          Color bracketBackColor = this.transferToColor(arrBracketBackColor, this.setting.colorStyle.bracketBackColor);
          Color lineBackColor = this.transferToColor(arrLineBackColor, this.setting.colorStyle.lineBackColor);
          Color wordBackColor = this.transferToColor(arrWordBackColor, this.setting.colorStyle.wordBackColor);
          Color markBackColor = this.transferToColor(arrMarkBackColor, this.setting.colorStyle.markBackColor);
          Color bookmarkColor = this.transferToColor(arrBookmarkColor, this.setting.colorStyle.bookmarkColor);
          Color lineNumberViewFontColor = this.transferToColor(arrLineNumberViewFontColor, this.setting.colorStyle.lineNumberViewFontColor);
          Color lineNumberViewBackColor = this.transferToColor(arrLineNumberViewBackColor, this.setting.colorStyle.lineNumberViewBackColor);
          Color highlightColor1 = this.transferToColor(arrHighlightColor1, this.setting.colorStyle.highlightColor1);
          Color highlightColor2 = this.transferToColor(arrHighlightColor2, this.setting.colorStyle.highlightColor2);
          Color highlightColor3 = this.transferToColor(arrHighlightColor3, this.setting.colorStyle.highlightColor3);
          Color highlightColor4 = this.transferToColor(arrHighlightColor4, this.setting.colorStyle.highlightColor4);
          Color highlightColor5 = this.transferToColor(arrHighlightColor5, this.setting.colorStyle.highlightColor5);
          this.setting.colorStyle = new ColorStyle();
          this.setting.colorStyle.fontColor = fontColor;
          this.setting.colorStyle.backColor = backColor;
          this.setting.colorStyle.caretColor = caretColor;
          this.setting.colorStyle.selFontColor = selFontColor;
          this.setting.colorStyle.selBackColor = selBackColor;
          this.setting.colorStyle.bracketBackColor = bracketBackColor;
          this.setting.colorStyle.lineBackColor = lineBackColor;
          this.setting.colorStyle.wordBackColor = wordBackColor;
          this.setting.colorStyle.markBackColor = markBackColor;
          this.setting.colorStyle.bookmarkColor = bookmarkColor;
          this.setting.colorStyle.lineNumberViewFontColor = lineNumberViewFontColor;
          this.setting.colorStyle.lineNumberViewBackColor = lineNumberViewBackColor;
          this.setting.colorStyle.highlightColor1 = highlightColor1;
          this.setting.colorStyle.highlightColor2 = highlightColor2;
          this.setting.colorStyle.highlightColor3 = highlightColor3;
          this.setting.colorStyle.highlightColor4 = highlightColor4;
          this.setting.colorStyle.highlightColor5 = highlightColor5;
        }
      }
    }
  }

  /**
   * 将字符串转化为字符编码格式
   * 
   * @param value 字符串
   * @return 字符编码格式
   */
  private CharEncoding transferToCharEncoding(String value) {
    if ("US-ASCII".equalsIgnoreCase(value)) {
      return CharEncoding.ANSI;
    } else if ("UTF-16BE".equalsIgnoreCase(value)) {
      return CharEncoding.UBE;
    } else if ("UTF-16LE".equalsIgnoreCase(value)) {
      return CharEncoding.ULE;
    } else if ("UTF-8".equalsIgnoreCase(value)) {
      return CharEncoding.UTF8;
    } else if ("UTF-8-NO-BOM".equalsIgnoreCase(value)) {
      return CharEncoding.UTF8_NO_BOM;
    } else {
      return CharEncoding.GB18030;
    }
  }

  /**
   * 将字符串转化为换行符格式
   * 
   * @param value 字符串
   * @return 换行符格式
   */
  private LineSeparator transferToLineSeparator(String value) {
    if ("Unix".equalsIgnoreCase(value)) {
      return LineSeparator.UNIX;
    } else if ("Macintosh".equalsIgnoreCase(value)) {
      return LineSeparator.MACINTOSH;
    } else if ("Windows".equalsIgnoreCase(value)) {
      return LineSeparator.WINDOWS;
    } else {
      return LineSeparator.DEFAULT;
    }
  }

  /**
   * 将red、green、blue、alpha各颜色分量组成的字符串数组，转化为颜色
   * 
   * @param arrColor 各颜色分量的字符串数组
   * @param index 当前颜色在配色方案中的索引值
   * @return 颜色
   */
  private Color transferToColor(String[] arrColor, Color defaultColor) {
    int red = -1;
    int green = -1;
    int blue = -1;
    int alpha = 255;
    int length = arrColor.length;
    try {
      if (length >= 3) {
        red = Integer.parseInt(arrColor[0]);
        green = Integer.parseInt(arrColor[1]);
        blue = Integer.parseInt(arrColor[2]);
        if (length >= 4) {
          alpha = Integer.parseInt(arrColor[3]);
        }
      }
      return new Color(red, green, blue, alpha);
    } catch (Exception x) {
      // x.printStackTrace();
      return defaultColor;
    }
  }

  /**
   * FindReplace节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseFindReplace(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        parseFindReplace(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        String value = node.getTextContent().trim();
        if (!Util.isTextEmpty(value)) {
          boolean logic = false;
          if (value.equalsIgnoreCase("true")) {
            logic = true;
          }
          if (key.equalsIgnoreCase("matchCase")) {
            this.setting.matchCase = logic;
          } else if (key.equalsIgnoreCase("matchWholeWord")) {
            this.setting.matchWholeWord = logic;
          } else if (key.equalsIgnoreCase("isWrap")) {
            this.setting.isWrap = logic;
          } else if (key.equalsIgnoreCase("findDown")) {
            this.setting.findDown = logic;
          } else if (key.equalsIgnoreCase("addBookmark")) {
            this.setting.addBookmark = logic;
          } else if (key.equalsIgnoreCase("clearBookmark")) {
            this.setting.clearBookmark = logic;
          } else if (key.equalsIgnoreCase("clearMark")) {
            this.setting.clearMark = logic;
          } else if (key.equalsIgnoreCase("searchStyle")) {
            int style = this.getInt(value, 0);
            switch (style) {
            case 1:
              this.setting.searchStyle = SearchStyle.TRANSFER;
              break;
            case 2:
              this.setting.searchStyle = SearchStyle.PATTERN;
              break;
            case 0:
            default:
              this.setting.searchStyle = SearchStyle.DEFAULT;
              break;
            }
          }
        }
      }
    }
  }

  /**
   * View节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseView(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        parseView(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        String value = node.getTextContent().trim();
        if (!Util.isTextEmpty(value)) {
          boolean logic = false;
          if (value.equalsIgnoreCase("true")) {
            logic = true;
          }
          if (key.equalsIgnoreCase("viewToolBar")) {
            this.setting.viewToolBar = logic;
          } else if (key.equalsIgnoreCase("viewStateBar")) {
            this.setting.viewStateBar = logic;
          } else if (key.equalsIgnoreCase("viewFileTree")) {
            this.setting.viewFileTree = logic;
          } else if (key.equalsIgnoreCase("viewLineNumber")) {
            this.setting.viewLineNumber = logic;
          } else if (key.equalsIgnoreCase("viewSearchResult")) {
            this.setting.viewSearchResult = logic;
          } else if (key.equalsIgnoreCase("viewAlwaysOnTop")) {
            this.setting.viewAlwaysOnTop = logic;
          } else if (key.equalsIgnoreCase("viewLockResizable")) {
            this.setting.viewLockResizable = logic;
          } else if (key.equalsIgnoreCase("viewTabPolicy")) {
            this.setting.viewTabPolicy = logic;
          } else if (key.equalsIgnoreCase("viewClickToClose")) {
            this.setting.viewClickToClose = logic;
          } else if (key.equalsIgnoreCase("viewTabIcon")) {
            this.setting.viewTabIcon = logic;
          } else if (key.equalsIgnoreCase("viewLookAndFeel")) {
            int id = this.getInt(value, -1);
            if (id >= Util.LOOK_AND_FEEL_INFOS.length) {
              id = -1;
            }
            this.setting.viewLookAndFeel = id;
          }
        }
      } else {
        if (node.getNodeName().equalsIgnoreCase("viewFrameSize")) {
          String strWidth = ((Element) node).getAttribute("width");
          String strHeight = ((Element) node).getAttribute("height");
          int width = this.getInt(strWidth, Util.DEFAULT_FRAME_WIDTH);
          int height = this.getInt(strHeight, Util.DEFAULT_FRAME_HEIGHT);
          this.setting.viewFrameSize = new int[] { width, height };
        }
      }
    }
  }

  /**
   * FileChooser节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseFileChooser(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        parseFileChooser(node.getChildNodes()); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        String value = node.getTextContent().trim();
        if (!Util.isTextEmpty(value)) {
          boolean logic = false;
          if (value.equalsIgnoreCase("true")) {
            logic = true;
          }
          if (key.equalsIgnoreCase("showHiddenFiles")) {
            this.setting.showHiddenFiles = logic;
          } else if (key.equalsIgnoreCase("defaultView")) {
            int view = this.getInt(value, 0);
            if (view != 0 && view != 1) {
              view = 0;
            }
            this.setting.defaultView = view;
          } else if (key.equalsIgnoreCase("defaultDirectory")) {
            this.setting.defaultDirectory = value;
          }
        }
      }
    }
  }

  /**
   * Favorites节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseFavorites(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        parseFavorites(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        String value = node.getTextContent().trim();
        if (!Util.isTextEmpty(value)) {
          if (key.equalsIgnoreCase("favorite")) {
            File file = new File(value);
            if (!this.setting.favoriteList.contains(value)) {
              this.setting.favoriteList.add(value);
            }
          }
        }
      }
    }
  }

  /**
   * Files节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseFiles(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        parseFiles(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        String value = node.getTextContent().trim();
        if (!Util.isTextEmpty(value)) {
          if (key.equalsIgnoreCase("file")) {
            File file = new File(value);
            if (!file.exists()) {
              return;
            }
            try {
              boolean isExist = false;
              String strFile = file.getCanonicalPath();
              for (FileHistoryBean bean : this.setting.fileHistoryList) {
                if (value.equals(bean.getFileName()) || strFile.equals(bean.getFileName())) {
                  isExist = true;
                  break;
                }
              }
              if (!isExist) {
                String strFrozen = ((Element) node.getParentNode()).getAttribute("isFrozen");
                String strDisplayBinary = ((Element) node.getParentNode()).getAttribute("isDisplayBinary");
                String strCaretIndex = ((Element) node.getParentNode()).getAttribute("caretIndex");
                boolean isFrozen = "true".equalsIgnoreCase(strFrozen);
                boolean isDisplayBinary = "true".equalsIgnoreCase(strDisplayBinary);
                int caretIndex = this.getInt(strCaretIndex, Util.DEFAULT_CARET_INDEX);
                this.setting.fileHistoryList.add(new FileHistoryBean(strFile, isFrozen, isDisplayBinary, caretIndex));
              }
            } catch (Exception x) {
              // x.printStackTrace();
            }
          }
        }
      }
    }
  }

  /**
   * Shortcuts节点的解析方法
   * 
   * @param nodeList 节点列表
   */
  private void parseShortcuts(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        parseShortcuts(list); // 递归调用
      } else {
        if (node.getNodeName().equalsIgnoreCase("shortcut")) {
          String strName = ((Element) node).getAttribute("name").trim();
          String strValue = ((Element) node).getAttribute("value").trim();
          if (strValue == null) {
            strValue = "";
          }
          if (!Util.isTextEmpty(strName)) {
            this.setting.shortcutMap.put(strName, strValue);
          }
        }
      }
    }
  }

  /**
   * 将文本转换为数字
   * @param value 文本
   * @param defaultValue 默认值
   * @return 数字
   */
  private int getInt(String value, int defaultValue) {
    int number = defaultValue;
    try {
      number = Integer.parseInt(value);
    } catch (Exception x) {
      // x.printStackTrace();
    }
    return number;
  }

  /**
   * 初始化存放所有快捷键的设置的哈希表
   */
  public void initShortcuts() {
    int length = Util.SHORTCUT_NAMES.length;
    for (int i = 0; i < length; i++) {
      this.setting.shortcutMap.put(Util.SHORTCUT_NAMES[i], Util.SHORTCUT_VALUES[i]);
    }
  }

  /**
   * 将软件设置保存到XML配置文件的方法
   */
  public void save() {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    try {
      DocumentBuilder builder = factory.newDocumentBuilder();
      URL url = ClassLoader.getSystemResource("res/" + Util.SETTING_XML);
      Document document = builder.parse(url.openStream());
      Element root = document.getDocumentElement();
      NodeList nodeList = root.getElementsByTagName("TextArea");
      saveTextArea(nodeList);
      nodeList = root.getElementsByTagName("FindReplace");
      saveFindReplace(nodeList);
      nodeList = root.getElementsByTagName("View");
      saveView(nodeList);
      nodeList = root.getElementsByTagName("FileChooser");
      saveFileChooser(nodeList);
      nodeList = root.getElementsByTagName("favorite");
      saveFavorites(nodeList, root, document);
      nodeList = root.getElementsByTagName("file");
      saveFiles(nodeList, root, document);
      nodeList = root.getElementsByTagName("shortcut");
      saveShortcuts(nodeList, root, document);
      // 以下操作最终将数据写入到硬盘文件中
      TransformerFactory tff = TransformerFactory.newInstance();
      Transformer tf = tff.newTransformer();
      DOMSource ds = new DOMSource(document);
      StreamResult sr = new StreamResult(this.file);
      tf.transform(ds, sr);
    } catch (Exception x) {
      // x.printStackTrace();
    }
  }

  /**
   * TextArea节点的保存方法
   * 
   * @param nodeList 节点列表
   */
  private void saveTextArea(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        saveTextArea(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        if (key.equalsIgnoreCase("isLineWrap")) {
          node.setTextContent(String.valueOf(this.setting.isLineWrap));
        } else if (key.equalsIgnoreCase("isWrapStyleWord")) {
          node.setTextContent(String.valueOf(this.setting.isWrapStyleWord));
        } else if (key.equalsIgnoreCase("autoIndent")) {
          node.setTextContent(String.valueOf(this.setting.autoIndent));
        } else if (key.equalsIgnoreCase("tabReplaceBySpace")) {
          node.setTextContent(String.valueOf(this.setting.tabReplaceBySpace));
        } else if (key.equalsIgnoreCase("tabSize")) {
          node.setTextContent(String.valueOf(this.setting.tabSize));
        } else if (key.equalsIgnoreCase("autoComplete")) {
          node.setTextContent(String.valueOf(this.setting.autoComplete));
        } else if (key.equalsIgnoreCase("defaultCharEncoding")) {
          node.setTextContent(this.setting.defaultCharEncoding.getName());
        } else if (key.equalsIgnoreCase("defaultLineSeparator")) {
          node.setTextContent(this.setting.defaultLineSeparator.getValue());
        }
      } else {
        if (node.getNodeName().equalsIgnoreCase("font")) {
          Element element = (Element) node;
          element.setAttribute("name", this.setting.font.getFamily());
          element.setAttribute("style", String.valueOf(this.setting.font.getStyle()));
          element.setAttribute("size", String.valueOf(this.setting.font.getSize()));
        } else if (node.getNodeName().equalsIgnoreCase("colorStyle")) {
          if (this.setting.colorStyle != null) {
            Element element = (Element) node;
            Color fontColor = this.setting.colorStyle.fontColor;
            Color backColor = this.setting.colorStyle.backColor;
            Color caretColor = this.setting.colorStyle.caretColor;
            Color selFontColor = this.setting.colorStyle.selFontColor;
            Color selBackColor = this.setting.colorStyle.selBackColor;
            Color bracketBackColor = this.setting.colorStyle.bracketBackColor;
            Color lineBackColor = this.setting.colorStyle.lineBackColor;
            Color wordBackColor = this.setting.colorStyle.wordBackColor;
            Color markBackColor = this.setting.colorStyle.markBackColor;
            Color bookmarkColor = this.setting.colorStyle.bookmarkColor;
            Color lineNumberViewFontColor = this.setting.colorStyle.lineNumberViewFontColor;
            Color lineNumberViewBackColor = this.setting.colorStyle.lineNumberViewBackColor;
            Color highlightColor1 = this.setting.colorStyle.highlightColor1;
            Color highlightColor2 = this.setting.colorStyle.highlightColor2;
            Color highlightColor3 = this.setting.colorStyle.highlightColor3;
            Color highlightColor4 = this.setting.colorStyle.highlightColor4;
            Color highlightColor5 = this.setting.colorStyle.highlightColor5;
            element.setAttribute("fontColor", 
                fontColor.getRed() + "," + fontColor.getGreen() + "," + fontColor.getBlue() + "," + fontColor.getAlpha());
            element.setAttribute("backColor", 
                backColor.getRed() + "," + backColor.getGreen() + "," + backColor.getBlue() + "," + backColor.getAlpha());
            element.setAttribute("caretColor", 
                caretColor.getRed() + "," + caretColor.getGreen() + "," + caretColor.getBlue() + "," + caretColor.getAlpha());
            element.setAttribute("selFontColor", 
                selFontColor.getRed() + "," + selFontColor.getGreen() + "," + selFontColor.getBlue() + "," + selFontColor.getAlpha());
            element.setAttribute("selBackColor", 
                selBackColor.getRed() + "," + selBackColor.getGreen() + "," + selBackColor.getBlue() + "," + selBackColor.getAlpha());
            element.setAttribute("bracketBackColor", 
                bracketBackColor.getRed() + "," + bracketBackColor.getGreen() + "," + bracketBackColor.getBlue() + "," + bracketBackColor.getAlpha());
            element.setAttribute("lineBackColor", 
                lineBackColor.getRed() + "," + lineBackColor.getGreen() + "," + lineBackColor.getBlue() + "," + lineBackColor.getAlpha());
            element.setAttribute("wordBackColor", 
                wordBackColor.getRed() + "," + wordBackColor.getGreen() + "," + wordBackColor.getBlue() + "," + wordBackColor.getAlpha());
            element.setAttribute("markBackColor", 
                markBackColor.getRed() + "," + markBackColor.getGreen() + "," + markBackColor.getBlue() + "," + markBackColor.getAlpha());
            element.setAttribute("bookmarkColor", 
                bookmarkColor.getRed() + "," + bookmarkColor.getGreen() + "," + bookmarkColor.getBlue() + "," + bookmarkColor.getAlpha());
            element.setAttribute("lineNumberViewFontColor", 
                lineNumberViewFontColor.getRed() + "," + lineNumberViewFontColor.getGreen() + "," + lineNumberViewFontColor.getBlue() + "," + lineNumberViewFontColor.getAlpha());
            element.setAttribute("lineNumberViewBackColor", 
                lineNumberViewBackColor.getRed() + "," + lineNumberViewBackColor.getGreen() + "," + lineNumberViewBackColor.getBlue() + "," + lineNumberViewBackColor.getAlpha());
            element.setAttribute("highlightColor1", 
                highlightColor1.getRed() + "," + highlightColor1.getGreen() + "," + highlightColor1.getBlue() + "," + highlightColor1.getAlpha());
            element.setAttribute("highlightColor2", 
                highlightColor2.getRed() + "," + highlightColor2.getGreen() + "," + highlightColor2.getBlue() + "," + highlightColor2.getAlpha());
            element.setAttribute("highlightColor3", 
                highlightColor3.getRed() + "," + highlightColor3.getGreen() + "," + highlightColor3.getBlue() + "," + highlightColor3.getAlpha());
            element.setAttribute("highlightColor4", 
                highlightColor4.getRed() + "," + highlightColor4.getGreen() + "," + highlightColor4.getBlue() + "," + highlightColor4.getAlpha());
            element.setAttribute("highlightColor5", 
                highlightColor5.getRed() + "," + highlightColor5.getGreen() + "," + highlightColor5.getBlue() + "," + highlightColor5.getAlpha());
          }
        }
      }
    }
  }

  /**
   * FindReplace节点的保存方法
   * 
   * @param nodeList 节点列表
   */
  private void saveFindReplace(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        saveFindReplace(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        if (key.equalsIgnoreCase("matchCase")) {
          node.setTextContent(String.valueOf(this.setting.matchCase));
        } else if (key.equalsIgnoreCase("matchWholeWord")) {
          node.setTextContent(String.valueOf(this.setting.matchWholeWord));
        } else if (key.equalsIgnoreCase("isWrap")) {
          node.setTextContent(String.valueOf(this.setting.isWrap));
        } else if (key.equalsIgnoreCase("findDown")) {
          node.setTextContent(String.valueOf(this.setting.findDown));
        } else if (key.equalsIgnoreCase("addBookmark")) {
          node.setTextContent(String.valueOf(this.setting.addBookmark));
        } else if (key.equalsIgnoreCase("clearBookmark")) {
          node.setTextContent(String.valueOf(this.setting.clearBookmark));
        } else if (key.equalsIgnoreCase("clearMark")) {
          node.setTextContent(String.valueOf(this.setting.clearMark));
        } else if (key.equalsIgnoreCase("searchStyle")) {
          int style = 0;
          switch (this.setting.searchStyle) {
          case DEFAULT:
          default:
            style = 0;
            break;
          case TRANSFER:
            style = 1;
            break;
          case PATTERN:
            style = 2;
            break;
          }
          node.setTextContent(String.valueOf(style));
        }
      }
    }
  }

  /**
   * View节点的保存方法
   * 
   * @param nodeList 节点列表
   */
  private void saveView(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        NodeList list = node.getChildNodes();
        saveView(list); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        if (key.equalsIgnoreCase("viewToolBar")) {
          node.setTextContent(String.valueOf(this.setting.viewToolBar));
        } else if (key.equalsIgnoreCase("viewStateBar")) {
          node.setTextContent(String.valueOf(this.setting.viewStateBar));
        } else if (key.equalsIgnoreCase("viewFileTree")) {
          node.setTextContent(String.valueOf(this.setting.viewFileTree));
        } else if (key.equalsIgnoreCase("viewLineNumber")) {
          node.setTextContent(String.valueOf(this.setting.viewLineNumber));
        } else if (key.equalsIgnoreCase("viewSearchResult")) {
          node.setTextContent(String.valueOf(this.setting.viewSearchResult));
        } else if (key.equalsIgnoreCase("viewAlwaysOnTop")) {
          node.setTextContent(String.valueOf(this.setting.viewAlwaysOnTop));
        } else if (key.equalsIgnoreCase("viewLockResizable")) {
          node.setTextContent(String.valueOf(this.setting.viewLockResizable));
        } else if (key.equalsIgnoreCase("viewTabPolicy")) {
          node.setTextContent(String.valueOf(this.setting.viewTabPolicy));
        } else if (key.equalsIgnoreCase("viewClickToClose")) {
          node.setTextContent(String.valueOf(this.setting.viewClickToClose));
        } else if (key.equalsIgnoreCase("viewTabIcon")) {
          node.setTextContent(String.valueOf(this.setting.viewTabIcon));
        } else if (key.equalsIgnoreCase("viewLookAndFeel")) {
          node.setTextContent(String.valueOf(this.setting.viewLookAndFeel));
        }
      } else {
        if (node.getNodeName().equalsIgnoreCase("viewFrameSize")) {
          Element element = (Element) node;
          element.setAttribute("width", String.valueOf(this.setting.viewFrameSize[0]));
          element.setAttribute("height", String.valueOf(this.setting.viewFrameSize[1]));
        }
      }
    }
  }

  /**
   * FileChooser节点的保存方法
   * 
   * @param nodeList 节点列表
   */
  private void saveFileChooser(NodeList nodeList) {
    for (int i = 0; i < nodeList.getLength(); i++) {
      Node node = nodeList.item(i);
      if (node.hasChildNodes()) {
        saveFileChooser(node.getChildNodes()); // 递归调用
      } else if (node.getNodeType() == Node.TEXT_NODE) {
        String key = node.getParentNode().getNodeName();
        if (key.equalsIgnoreCase("showHiddenFiles")) {
          node.setTextContent(String.valueOf(this.setting.showHiddenFiles));
        } else if (key.equalsIgnoreCase("defaultView")) {
          node.setTextContent(String.valueOf(this.setting.defaultView));
        } else if (key.equalsIgnoreCase("defaultDirectory")) {
          node.setTextContent(this.setting.defaultDirectory);
        }
      }
    }
  }

  /**
   * Favorites节点的保存方法
   * 
   * @param nodeList 节点列表
   * @param element 父级标签元素
   * @param document 整个XML文档
   */
  private void saveFavorites(NodeList nodeList, Element element, Document document) {
    String str = "\n    ";
    int length = nodeList.getLength();
    for (int i = 0; i < length; i++) {
      Node node = nodeList.item(0);
      node.getParentNode().removeChild(node);
    }
    nodeList = element.getElementsByTagName("Favorites");
    nodeList.item(0).setTextContent("");
    Element e = null;
    for (String favorite : this.setting.favoriteList) {
      nodeList.item(0).appendChild(document.createTextNode(str));
      e = document.createElement("favorite");
      e.setTextContent(favorite);
      nodeList.item(0).appendChild(e);
    }
    nodeList.item(0).appendChild(document.createTextNode("\n  "));
  }

  /**
   * Files节点的保存方法
   * 
   * @param nodeList 节点列表
   * @param element 父级标签元素
   * @param document 整个XML文档
   */
  private void saveFiles(NodeList nodeList, Element element, Document document) {
    String str = "\n    ";
    int length = nodeList.getLength();
    for (int i = 0; i < length; i++) {
      Node node = nodeList.item(0);
      node.getParentNode().removeChild(node);
    }
    nodeList = element.getElementsByTagName("Files");
    nodeList.item(0).setTextContent("");
    Element e = null;
    for (FileHistoryBean bean : this.setting.fileHistoryList) {
      nodeList.item(0).appendChild(document.createTextNode(str));
      e = document.createElement("file");
      e.setTextContent(bean.getFileName());
      e.setAttribute("isFrozen", String.valueOf(bean.getFrozen()));
      e.setAttribute("isDisplayBinary", String.valueOf(bean.getDisplayBinary()));
      e.setAttribute("caretIndex", String.valueOf(bean.getCaretIndex()));
      nodeList.item(0).appendChild(e);
    }
    nodeList.item(0).appendChild(document.createTextNode("\n  "));
  }

  /**
   * Shortcuts节点的保存方法
   * 
   * @param nodeList 节点列表
   * @param element 父级标签元素
   * @param document 整个XML文档
   */
  private void saveShortcuts(NodeList nodeList, Element element, Document document) {
    final String str = "\n    ";
    int length = nodeList.getLength();
    for (int i = 0; i < length; i++) {
      Node node = nodeList.item(0);
      node.getParentNode().removeChild(node);
    }
    nodeList = element.getElementsByTagName("Shortcuts");
    nodeList.item(0).setTextContent("");
    Element e = null;
    int size = Util.SHORTCUT_NAMES.length;
    for ( int i = 0; i < size; i++) {
      String name = Util.SHORTCUT_NAMES[i];
      String value = this.setting.shortcutMap.get(name);
      if (Util.SHORTCUT_VALUES[i].equalsIgnoreCase(value)) { // 快捷键与默认统一的话，最终不写入XML配置文件
        continue;
      }
      nodeList.item(0).appendChild(document.createTextNode(str));
      e = document.createElement("shortcut");
      e.setAttribute("name", name);
      e.setAttribute("value", value);
      nodeList.item(0).appendChild(e);
    }
    nodeList.item(0).appendChild(document.createTextNode("\n  "));
  }

  /**
   * 删除XML配置文件
   */
  public void deleteSettingFile() {
    if (this.file.exists()) {
      this.file.delete();
    }
  }
}
