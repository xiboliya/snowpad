/**
 * Copyright (C) 2013 冰原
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
import java.util.ArrayList;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;

import com.xiboliya.snowpad.base.BaseFileFilter;
import com.xiboliya.snowpad.util.Util;

/**
 * "打开"文件选择器
 * 
 * @author 冰原
 * 
 */
public class OpenFileChooser extends CustomFileChooser {
  private static final long serialVersionUID = 1L;

  private File[] approvedFiles = null; // 确认时校验通过的文件集合，支持多选

  public OpenFileChooser() {
    super();
    this.setDefaultDialogTitle("打开");
    this.setMultiSelectionEnabled(true);
    Util.addChoosableFileFilters(this);
  }

  /**
   * 重新指定选中文件时，清除上一次确认的校验结果
   */
  @Override
  public void setSelectedFile(File file) {
    this.approvedFiles = null;
    super.setSelectedFile(file);
  }

  /**
   * 获取确认时校验通过的全部文件
   */
  @Override
  public File[] getSelectedFiles() {
    if (this.approvedFiles != null) {
      return this.approvedFiles.clone();
    }
    return super.getSelectedFiles();
  }

  /**
   * 当用户确认时调用：逐个校验选中的文件后确认，保持多选结果
   */
  @Override
  public void approveSelection() {
    File[] files = super.getSelectedFiles(); // 取基类收集的全部选中文件
    if (files == null || files.length == 0) { // 未选择任何文件时，弹出提示框并保持对话框打开
      JOptionPane.showMessageDialog(this.getDialogParent(), "请选择文件！", Util.SOFTWARE,
          JOptionPane.CANCEL_OPTION);
      return;
    }
    FileFilter fileFilter = this.getFileFilter(); // 获取当前的文件过滤器
    ArrayList<File> checked = new ArrayList<File>();
    for (File file : files) {
      File result = file;
      if (fileFilter instanceof BaseFileFilter) { // 避免当前为默认过滤器时，而产生异常
        BaseFileFilter baseFileFilter = (BaseFileFilter) fileFilter;
        result = Util.checkFileName(file.getAbsolutePath(), baseFileFilter,
            baseFileFilter.getExt());
      }
      if (result != null && result.exists()) {
        checked.add(result);
      }
    }
    if (checked.isEmpty()) { // 选择的文件均不存在时，将弹出提示框
      JOptionPane.showMessageDialog(this.getDialogParent(), "文件不存在，请重新选择！", Util.SOFTWARE,
          JOptionPane.CANCEL_OPTION);
      return;
    }
    File[] result = checked.toArray(new File[checked.size()]);
    super.setSelectedFile(result[0]); // 保持getSelectedFile()返回首个文件
    this.approvedFiles = result;
    super.approveSelection();
  }
}
