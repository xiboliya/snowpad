/**
 * Copyright (C) 2026 冰原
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

package com.xiboliya.snowpad.chooser;

import java.io.File;
import javax.swing.JOptionPane;

import com.xiboliya.snowpad.util.Util;

/**
 * "选择目录"文件选择器，仅用于浏览并选取一个目录，不套用文件过滤器。
 * 
 * @author 冰原
 * 
 */
public class OpenDirChooser extends CustomFileChooser {
  private static final long serialVersionUID = 1L;

  public OpenDirChooser() {
    super();
    this.setDefaultDialogTitle("选择目录");
  }

  /**
   * 当用户确认时调用：仅接受有效目录，避免在"计算机"视图下确认空目录
   */
  @Override
  public void approveSelection() {
    File file = this.getSelectedFile();
    if (file == null || !file.isDirectory()) { // 未选中有效目录时，提示并保持对话框打开
      JOptionPane.showMessageDialog(this.getDialogParent(), "请选择目录！", Util.SOFTWARE,
          JOptionPane.CANCEL_OPTION);
      return;
    }
    super.approveSelection();
  }
}
