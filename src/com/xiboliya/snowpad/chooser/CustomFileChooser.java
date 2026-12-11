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

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.swing.AbstractButton;
import javax.swing.AbstractListModel;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.ScrollPaneConstants;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileSystemView;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;

import com.xiboliya.snowpad.base.BaseButton;
import com.xiboliya.snowpad.util.Util;

/**
 * 自定义的文件选择器，用于替换系统提供的JFileChooser。
 * 接口与JFileChooser保持兼容，可直接继承并重写approveSelection()方法。
 * 支持"列表"与"详细信息"两种显示方式。
 * 
 * @author 冰原
 * 
 */
public class CustomFileChooser extends JComponent {
  private static final long serialVersionUID = 1L;
  /**
   * 选择"确认"时的返回值，与JFileChooser.APPROVE_OPTION一致
   */
  public static final int APPROVE_OPTION = 0;
  /**
   * 选择"取消"或直接关闭窗口时的返回值，与JFileChooser.CANCEL_OPTION一致
   */
  public static final int CANCEL_OPTION = 1;

  private static final String[] COLUMN_NAMES = { "名称", "大小", "修改时间" };
  private static final String CARD_LIST = "list"; // 列表显示方式的卡片名称
  private static final String CARD_DETAIL = "detail"; // 详细信息显示方式的卡片名称
  private static final String COMPUTER_NAME = "计算机"; // "计算机"快速访问项的名称
  private static final int ICON_SIZE = 16; // 列表项图标的大小
  private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm");

  // 各列的排序规则，供两种显示方式共用；目录始终排在文件前面
  private static final Comparator<File> NAME_COMPARATOR = new Comparator<File>() {
    public int compare(File file1, File file2) {
      boolean isDir1 = file1.isDirectory();
      boolean isDir2 = file2.isDirectory();
      if (isDir1 != isDir2) {
        return isDir1 ? -1 : 1;
      }
      return compareNamesIgnoreCase(file1.getName(), file2.getName());
    }
  };
  private static final Comparator<File> SIZE_COMPARATOR = new Comparator<File>() {
    public int compare(File file1, File file2) {
      return compareLong(file1.isFile() ? file1.length() : -1L,
          file2.isFile() ? file2.length() : -1L);
    }
  };
  private static final Comparator<File> DATE_COMPARATOR = new Comparator<File>() {
    public int compare(File file1, File file2) {
      return compareLong(file1.lastModified(), file2.lastModified());
    }
  };

  // ---------- 对话框与公共状态 ----------
  private int dialogResult = CANCEL_OPTION; // 对话框的返回结果
  private File currentDirectory = createInitialDirectory(); // 当前目录，首次打开时取配置的默认目录
  private File selectedFile = null; // 当前选中的单个文件
  private File[] selectedFiles = new File[0]; // 当前选中的多个文件
  private boolean multiSelectionEnabled = false; // 是否允许选择多个文件
  private boolean directorySelectionMode = false; // 是否处于"只选目录"模式（供选择默认目录用）
  private boolean showHiddenFiles = Util.setting.showHiddenFiles; // 是否显示隐藏文件，默认取软件配置
  private String dialogTitle = ""; // 通过setDialogTitle设置的标题，优先使用
  private String defaultDialogTitle = "打开"; // 未设置标题时按打开/保存模式显示的默认标题
  private FileFilter fileFilter = null; // 当前的文件过滤器
  private final List<FileFilter> choosableFilters = new ArrayList<FileFilter>(); // 可供选择的过滤器集合
  private final FileFilter acceptAllFileFilter = new AcceptAllFileFilter(); // 接受所有文件的过滤器
  private final List<File> backStack = new ArrayList<File>(); // "后退"目录栈
  private final List<File> forwardStack = new ArrayList<File>(); // "前进"目录栈
  private final List<File> displayFiles = new ArrayList<File>(); // 当前显示的文件集合，两种视图共享
  private boolean computerMode = false; // 是否处于"计算机"视图（显示磁盘根目录）
  private boolean saveMode = false; // 当前对话框是否为保存模式
  private boolean listMode = Util.setting.defaultView != 1; // 是否处于列表显示方式，默认取软件配置（0列表，1详细信息）
  private boolean refreshing = false; // 是否正在刷新，避免事件递归
  private boolean popupShownInSequence = false; // 本次鼠标点击序列是否已弹出快捷菜单，避免多阶段重复弹出
  private JDialog dialog = null; // 对话框主体，懒加载并复用

  // ---------- 顶部工具栏 ----------
  private SymbolButton btnBack = null; // 后退按钮
  private SymbolButton btnForward = null; // 前进按钮
  private SymbolButton btnUp = null; // 上级目录按钮
  private SymbolButton btnNewFolder = null; // 新建文件夹按钮
  private JComboBox<Object> pathCombo = null; // 显示当前路径的下拉列表，不可编辑
  private SymbolToggleButton btnListView = null; // "列表"切换按钮
  private SymbolToggleButton btnDetailView = null; // "详细信息"切换按钮

  // ---------- 中部：快速访问 + 文件显示区 + 就地改名编辑器 ----------
  private List<JToggleButton> placeButtons = null; // 快速访问按钮（可显示选中态）
  private List<File> placeDirectories = null; // 与placeButtons一一对应的目录，null表示"计算机"
  private JPanel pnlViews = null; // 两种显示方式的卡片容器
  private CardLayout cardLayout = null; // 卡片布局
  private JList<File> fileList = null; // 列表显示方式下的文件列表
  private FileListModel listModel = null; // 文件列表的数据模型
  private JTable table = null; // 详细信息显示方式下的文件表格
  private FileTableModel tableModel = null; // 文件表格的数据模型
  private TableRowSorter<FileTableModel> sorter = null; // 表格排序器
  private JLayeredPane pnlLayered = null; // 叠加容器，用于放置就地改名编辑器
  private JPanel renamePanel = null; // 就地改名编辑器面板（图标 + 输入框）
  private JLabel renameIconLabel = null; // 改名编辑器左侧显示的文件/目录图标
  private JTextField renameField = null; // 就地改名的输入框
  private File renamingFile = null; // 正在改名的文件或文件夹
  private javax.swing.Timer renameTimer = null; // 延迟进入改名，用于区分"再次单击"与"双击"
  private File lastClickedFile = null; // 上一次单击选中的文件，用于"再次单击进入改名"

  // ---------- 底部：文件名、过滤器与确认按钮 ----------
  private JTextField filenameField = null; // 文件名输入框
  private JComboBox<FileFilter> filterCombo = null; // 过滤器下拉框
  private BaseButton btnApprove = null; // 确认按钮

  // ---------- 右键菜单 ----------
  private JPopupMenu contextMenu = null; // 文件显示区域的右键菜单
  private JMenuItem mnuRename = null; // "重命名"菜单项
  private JMenuItem mnuDelete = null; // "删除"菜单项
  private JCheckBoxMenuItem mnuShowHidden = null; // "显示隐藏文件"菜单项
  private JMenuItem mnuNewFolder = null; // "新建文件夹"菜单项
  private JMenuItem mnuRefresh = null; // "刷新"菜单项

  /**
   * 构造方法
   */
  public CustomFileChooser() {
    super();
    this.setLayout(new BorderLayout());
  }

  /**
   * 根据配置创建首次打开时的目录。特殊值home（忽略大小写）表示用户主目录；
   * 其他值作为路径，有效时采用，否则回退到用户主目录。
   * 
   * @return 首次打开时的当前目录
   */
  private static File createInitialDirectory() {
    String path = Util.setting.defaultDirectory;
    if (!Util.isTextEmpty(path)) {
      String value = path.trim();
      if ("home".equalsIgnoreCase(value)) {
        return new File(System.getProperty("user.home"));
      }
      File directory = new File(value);
      if (directory.isDirectory()) {
        return directory;
      }
    }
    return new File(System.getProperty("user.home"));
  }

  /**
   * 显示"只选目录"样式的选择对话框，供首选项设置默认目录时使用。
   * 
   * @param parent 对话框的父组件
   * @return 用户确认时返回APPROVE_OPTION，否则返回CANCEL_OPTION
   */
  public int showDirectoryDialog(Component parent) {
    this.directorySelectionMode = true;
    this.selectedFile = null;
    return this.showDialog(parent, "选择目录", false);
  }

  /**
   * 显示"打开"样式的选择对话框
   * 
   * @param parent 对话框的父组件
   * @return 用户确认时返回APPROVE_OPTION，否则返回CANCEL_OPTION
   */
  public int showOpenDialog(Component parent) {
    this.directorySelectionMode = false;
    this.defaultDialogTitle = "打开";
    return this.showDialog(parent, "打开", false);
  }

  /**
   * 显示"保存"样式的选择对话框
   * 
   * @param parent 对话框的父组件
   * @return 用户确认时返回APPROVE_OPTION，否则返回CANCEL_OPTION
   */
  public int showSaveDialog(Component parent) {
    this.directorySelectionMode = false;
    this.defaultDialogTitle = "保存";
    return this.showDialog(parent, "保存", true);
  }

  /**
   * 构建并显示对话框
   * 
   * @param parent 对话框的父组件
   * @param approveText 确认按钮的默认文字
   * @param saveMode 是否为保存模式
   * @return 用户确认时返回APPROVE_OPTION，否则返回CANCEL_OPTION
   */
  private int showDialog(Component parent, String approveText, boolean saveMode) {
    this.saveMode = saveMode; // 记录打开/保存模式，确认时据此决定输入框与选中目录的优先级
    this.dialogResult = CANCEL_OPTION;
    this.backStack.clear();
    this.forwardStack.clear();
    if (this.dialog == null) {
      this.initDialog(parent, approveText, saveMode);
    }
    if (saveMode || !this.multiSelectionEnabled) { // 保存模式下不允许选择多个文件
      this.applySelectionMode(ListSelectionModel.SINGLE_SELECTION);
    } else {
      this.applySelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
    }
    this.setViewMode(this.listMode); // 保持上次使用的显示方式
    this.dialog.setTitle(this.getDialogTitle());
    this.dialog.setLocationRelativeTo(parent);
    if (this.selectedFile != null) { // 已设置选中文件时，定位到其所在目录并预填文件名
      File parentDir = this.selectedFile.getParentFile();
      if (parentDir != null && parentDir.isDirectory()) {
        this.currentDirectory = parentDir;
      }
      this.filenameField.setText(this.selectedFile.getName());
    } else {
      this.filenameField.setText("");
    }
    this.btnApprove.setText(approveText);
    this.filenameField.setEditable(!this.directorySelectionMode); // 只选目录时文件名输入框不参与
    if (this.computerMode) { // 保持"计算机"视图
      this.showDirectory(null);
    } else {
      this.navigate(this.currentDirectory, true);
    }
    this.dialog.setVisible(true);
    return this.dialogResult;
  }

  /**
   * 解析对话框的拥有者窗口。parent自身是可见Dialog时直接作为owner——owned dialog始终显示在
   * owner之上，避免从模态子对话框（如首选项）打开时被压到后面；其余情况上溯到顶层Frame，
   * 保证Windows下不与主窗口分离而独占任务栏；找不到可见窗口时回退到共享的隐藏Frame。
   * 
   * @param parent 对话框的父组件
   * @return 拥有者窗口，不为null
   */
  private java.awt.Window resolveDialogOwner(Component parent) {
    // getWindowAncestor()从parent的父组件开始查找，parent本身是Window时会返回null，需先单独判断
    java.awt.Window window;
    if (parent instanceof java.awt.Window) {
      window = (java.awt.Window) parent;
    } else {
      window = (parent == null) ? null : SwingUtilities.getWindowAncestor(parent);
    }
    // parent本身是可见Dialog时直接用它：owned dialog必在owner之上，解决模态子对话框的层级问题；
    // 该Dialog自身owned by顶层Frame，Windows任务栏归属依然正确。
    if (window instanceof java.awt.Dialog && window.isVisible()) {
      return window;
    }
    java.awt.Window top = window;
    while (top instanceof java.awt.Dialog && ((java.awt.Dialog) top).getOwner() != null) {
      top = ((java.awt.Dialog) top).getOwner(); // 从子Dialog上溯到主窗口Frame
    }
    if (top instanceof java.awt.Frame) {
      return top;
    }
    return JOptionPane.getRootFrame();
  }

  /**
   * 初始化对话框界面
   * 
   * @param parent 对话框的父组件
   * @param approveText 确认按钮的默认文字
   * @param saveMode 是否为保存模式
   */
  private void initDialog(Component parent, String approveText, boolean saveMode) {
    JDialog jDialog = new JDialog(this.resolveDialogOwner(parent), this.getDialogTitle(),
        java.awt.Dialog.ModalityType.APPLICATION_MODAL);
    jDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
    Dimension size = new Dimension(560, 360); // 默认尺寸即最小尺寸
    jDialog.setSize(size);
    jDialog.setMinimumSize(size);
    this.dialog = jDialog;
    this.initComponents(approveText, saveMode);
    // ESC键：改名过程中先取消改名，否则关闭对话框
    jDialog.getRootPane().registerKeyboardAction(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        if (renamingFile != null) {
          cancelRename();
        } else {
          cancelSelection();
        }
      }
    }, KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    jDialog.getRootPane().setDefaultButton(this.btnApprove);
  }

  /**
   * 初始化各个界面组件
   * 
   * @param approveText 确认按钮的默认文字
   * @param saveMode 是否为保存模式
   */
  private void initComponents(String approveText, boolean saveMode) {
    JPanel pnlMain = new JPanel(new BorderLayout(4, 4));
    pnlMain.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
    pnlMain.add(this.createToolbarPanel(), BorderLayout.NORTH);
    pnlMain.add(this.createCenterPanel(), BorderLayout.CENTER);
    pnlMain.add(this.createBottomPanel(approveText), BorderLayout.SOUTH);
    this.initContextMenu();
    // 不使用setComponentPopupMenu：macOS触摸板双指点击不会置位isPopupTrigger()，
    // 改为在mouseClicked中按BUTTON3显式弹出（与主窗口文本域一致）
    this.dialog.setContentPane(pnlMain);
  }

  /**
   * 创建顶部工具栏
   * 
   * @return 工具栏面板
   */
  private JPanel createToolbarPanel() {
    JPanel pnlToolbar = new JPanel(new GridBagLayout());
    JPanel pnlButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
    this.btnBack = new SymbolButton("←");
    this.btnBack.setToolTipText("后退");
    this.btnBack.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        goBack();
      }
    });
    this.btnForward = new SymbolButton("→");
    this.btnForward.setToolTipText("前进");
    this.btnForward.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        goForward();
      }
    });
    this.btnUp = new SymbolButton("↑");
    this.btnUp.setToolTipText("上级目录");
    this.btnUp.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        goUp();
      }
    });
    this.btnNewFolder = new SymbolButton("＋");
    this.btnNewFolder.setToolTipText("新建文件夹");
    this.btnNewFolder.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        createNewFolder();
      }
    });
    SymbolButton[] arrButtons = { this.btnBack, this.btnForward, this.btnUp, this.btnNewFolder };
    for (SymbolButton button : arrButtons) { // 所有按钮固定宽度，不随窗口宽度变化
      this.fixButtonWidth(button);
      pnlButtons.add(button);
    }
    this.fixPanelWidth(pnlButtons);
    this.pathCombo = new JComboBox<Object>();
    this.pathCombo.setEditable(false); // 只可选择，不可输入
    this.fixInputHeight(this.pathCombo); // 固定为项目统一高度，不被外观或按钮拉伸
    this.pathCombo.setPrototypeDisplayValue("MMMMMMMM"); // 保证一个合理的基准宽度
    this.pathCombo.setRenderer(new DefaultListCellRenderer() {
      private static final long serialVersionUID = 1L;

      public Component getListCellRendererComponent(JList<?> list, Object value,
          int index, boolean isSelected, boolean cellHasFocus) {
        super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
        if (value instanceof File) { // 每一级都显示完整路径，不缩进
          File file = (File) value;
          setText(file.getAbsolutePath());
          setToolTipText(file.getAbsolutePath());
        } else if (value != null) {
          setText(value.toString());
        }
        setIcon(getDirectoryIcon(value)); // 每一行文本前都显示目录图标
        setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4)); // 去掉前缀空白
        return this;
      }
    });
    this.pathCombo.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        if (refreshing) {
          return;
        }
        Object selected = pathCombo.getSelectedItem();
        if (selected instanceof File) { // 跳转到选中的父目录
          navigate((File) selected, false);
        } else if (COMPUTER_NAME.equals(selected)) { // 跳转到"计算机"
          navigateToComputer();
        }
      }
    });
    JPanel pnlView = this.createViewTogglePanel();
    GridBagConstraints gbc = new GridBagConstraints();
    gbc.gridy = 0;
    gbc.gridx = 0; // 左侧按钮组：固定宽度，不垂直拉伸
    gbc.weightx = 0;
    gbc.weighty = 0;
    gbc.fill = GridBagConstraints.NONE;
    pnlToolbar.add(pnlButtons, gbc);
    gbc.gridx = 1; // 路径下拉框：水平占据剩余宽度，高度保持自身首选值
    gbc.weightx = 1;
    gbc.fill = GridBagConstraints.HORIZONTAL;
    gbc.insets = new Insets(0, 4, 0, 4);
    pnlToolbar.add(this.pathCombo, gbc);
    gbc.gridx = 2; // 右侧显示方式切换：固定宽度，不垂直拉伸
    gbc.weightx = 0;
    gbc.fill = GridBagConstraints.NONE;
    gbc.insets = new Insets(0, 0, 0, 0);
    pnlToolbar.add(pnlView, gbc);
    return pnlToolbar;
  }

  /**
   * 固定按钮宽度，高度为当前外观的推荐高度
   * 
   * @param button 待处理的按钮
   */
  private void fixButtonWidth(AbstractButton button) {
    button.setMargin(new Insets(0, 0, 0, 0));
    // 与路径下拉框同高的正方形，各外观下顶部一行高度一致
    Dimension size = new Dimension(Util.INPUT_HEIGHT, Util.INPUT_HEIGHT);
    button.setPreferredSize(size);
    button.setMinimumSize(size);
    button.setMaximumSize(size);
    button.setFocusable(false); // 顶部按钮不参与焦点切换
  }

  /**
   * 固定面板宽度，使其不随窗口宽度变化
   * 
   * @param panel 待处理的面板
   */
  private void fixPanelWidth(JPanel panel) {
    Dimension size = panel.getPreferredSize();
    panel.setPreferredSize(size);
    panel.setMinimumSize(size);
    panel.setMaximumSize(size);
  }

  /**
   * 统一输入框/下拉框的高度，与项目其他页面保持一致（Util.INPUT_HEIGHT）
   * 
   * @param comp 待处理的输入组件
   */
  private void fixInputHeight(JComponent comp) {
    Dimension size = comp.getPreferredSize();
    size.height = Util.INPUT_HEIGHT;
    comp.setPreferredSize(size);
    comp.setMinimumSize(size);
  }

  /**
   * 统一对话框按钮的高度（Util.BUTTON_HEIGHT），并适度加宽
   * 
   * @param button 待处理的按钮
   */
  private void fixDialogButton(BaseButton button) {
    Dimension size = new Dimension(88, Util.BUTTON_HEIGHT);
    button.setPreferredSize(size);
    button.setMinimumSize(size);
    button.setMaximumSize(size);
  }

  /**
   * 创建用于切换显示方式的按钮组
   * 
   * @return 显示方式切换面板
   */
  private JPanel createViewTogglePanel() {
    JPanel pnlView = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
    this.btnListView = new SymbolToggleButton("≡", this.listMode);
    this.btnListView.setToolTipText("列表视图");
    this.btnListView.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        setViewMode(true);
      }
    });
    this.btnDetailView = new SymbolToggleButton("▓", !this.listMode);
    this.btnDetailView.setToolTipText("详细信息视图");
    this.btnDetailView.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        setViewMode(false);
      }
    });
    ButtonGroup group = new ButtonGroup(); // 两种显示方式只能选中其一
    group.add(this.btnListView);
    group.add(this.btnDetailView);
    this.fixButtonWidth(this.btnListView); // 同样固定宽度
    this.fixButtonWidth(this.btnDetailView);
    pnlView.add(this.btnListView);
    pnlView.add(this.btnDetailView);
    this.fixPanelWidth(pnlView);
    return pnlView;
  }

  /**
   * 创建中部面板，包含快速访问列表和文件显示区域
   * 
   * @return 中部面板
   */
  private JPanel createCenterPanel() {
    JPanel pnlCenter = new JPanel(new BorderLayout(4, 0));
    pnlCenter.add(this.createPlacesPanel(), BorderLayout.WEST);
    this.cardLayout = new CardLayout();
    this.pnlViews = new JPanel(this.cardLayout);
    this.pnlViews.add(this.createListView(), CARD_LIST);
    this.pnlViews.add(this.createDetailView(), CARD_DETAIL);
    // 用叠加容器承载文件显示区域，以便在其上放置就地改名的输入框
    this.pnlLayered = new JLayeredPane() {
      private static final long serialVersionUID = 1L;

      public void doLayout() {
        // 先让所有直接子组件（含改名面板）得到正常布局，
        // 否则renamePanel内的输入框尺寸会保持为0而看不见光标
        super.doLayout();
        if (pnlViews != null) { // 卡片容器始终铺满整个叠加容器
          pnlViews.setBounds(0, 0, getWidth(), getHeight());
        }
      }
    };
    this.pnlLayered.setLayout(null);
    this.pnlLayered.add(this.pnlViews, JLayeredPane.DEFAULT_LAYER);
    // 改名编辑器：左侧图标 + 右侧输入框，叠加在文件显示区之上
    this.renamePanel = new JPanel(new BorderLayout(6, 0));
    this.renamePanel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
    this.renameIconLabel = new JLabel();
    this.renamePanel.add(this.renameIconLabel, BorderLayout.WEST);
    this.renameField = this.createRenameField();
    this.renamePanel.add(this.renameField, BorderLayout.CENTER);
    this.renamePanel.setVisible(false);
    this.pnlLayered.add(this.renamePanel, JLayeredPane.PALETTE_LAYER);
    pnlCenter.add(this.pnlLayered, BorderLayout.CENTER);
    this.cardLayout.show(this.pnlViews, this.listMode ? CARD_LIST : CARD_DETAIL);
    return pnlCenter;
  }

  /**
   * 创建用于就地修改名称的输入框
   * 
   * @return 改名输入框
   */
  private JTextField createRenameField() {
    final JTextField field = new JTextField();
    field.setVisible(false);
    field.setBorder(BorderFactory.createLineBorder(new java.awt.Color(0, 102, 204), 1));
    field.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        commitRename();
      }
    });
    field.addFocusListener(new FocusAdapter() {
      public void focusLost(FocusEvent e) {
        commitRename(); // 失去焦点时提交修改
      }
    });
    field.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ESCAPE"), "cancelRename");
    field.getActionMap().put("cancelRename", new javax.swing.AbstractAction() {
      private static final long serialVersionUID = 1L;

      public void actionPerformed(ActionEvent e) {
        cancelRename();
      }
    });
    return field;
  }

  /**
   * 初始化文件显示区域的右键菜单
   */
  private void initContextMenu() {
    this.contextMenu = new JPopupMenu();
    this.mnuRename = new JMenuItem("重命名");
    this.mnuRename.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        renameSelectedFile();
      }
    });
    this.mnuDelete = new JMenuItem("删除");
    this.mnuDelete.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        deleteSelectedFiles();
      }
    });
    this.mnuShowHidden = new JCheckBoxMenuItem("显示隐藏文件", this.showHiddenFiles);
    this.mnuShowHidden.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        setShowHiddenFiles(mnuShowHidden.isSelected());
      }
    });
    this.mnuNewFolder = new JMenuItem("新建文件夹");
    this.mnuNewFolder.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        createNewFolder();
      }
    });
    this.mnuRefresh = new JMenuItem("刷新");
    this.mnuRefresh.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        refreshCurrentDirectory();
      }
    });
    this.contextMenu.add(this.mnuRename);
    this.contextMenu.add(this.mnuDelete);
    this.contextMenu.addSeparator();
    this.contextMenu.add(this.mnuShowHidden);
    this.contextMenu.addSeparator();
    this.contextMenu.add(this.mnuNewFolder);
    this.contextMenu.add(this.mnuRefresh);
  }

  /**
   * 根据当前目录权限与选中项状态刷新右键菜单
   */
  private void updateContextMenuState() {
    if (this.contextMenu == null) {
      return;
    }
    boolean canWrite = !this.computerMode && this.currentDirectory != null
        && this.currentDirectory.canWrite();
    List<File> selected = this.getSelectedFilesInView();
    this.mnuRename.setEnabled(canWrite && selected.size() == 1);
    this.mnuDelete.setEnabled(canWrite && !selected.isEmpty());
    this.mnuNewFolder.setEnabled(canWrite);
    this.mnuShowHidden.setSelected(this.showHiddenFiles);
    this.mnuRefresh.setEnabled(!this.computerMode && this.currentDirectory != null);
  }

  /**
   * 右键菜单的"重命名"：与再次单击选中项的行为一致
   */
  private void renameSelectedFile() {
    File file = this.getSingleSelectedFile();
    if (file != null) {
      this.tryStartRename(file); // 内部已检查当前目录的写权限
    }
  }

  /**
   * 右键菜单的"删除"：删除当前选中的文件或目录
   */
  private void deleteSelectedFiles() {
    List<File> files = this.getSelectedFilesInView();
    if (files.isEmpty() || this.computerMode || this.currentDirectory == null
        || !this.currentDirectory.canWrite()) {
      return;
    }
    String message = files.size() == 1
        ? "确定要删除“" + getDisplayName(files.get(0)) + "”吗？"
        : "确定要删除选中的 " + files.size() + " 个项目吗？";
    int result = JOptionPane.showConfirmDialog(this.getDialogParent(), message, Util.SOFTWARE,
        JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
    if (JOptionPane.YES_OPTION != result) {
      return;
    }
    List<String> failed = new ArrayList<String>();
    for (File file : files) {
      if (!deleteRecursively(file)) {
        failed.add(getDisplayName(file));
      }
    }
    this.refreshTable();
    this.selectFirstItem();
    if (!failed.isEmpty()) {
      StringBuilder names = new StringBuilder();
      for (String name : failed) {
        names.append(names.length() > 0 ? "、" : "").append(name);
      }
      this.showTip("以下项目删除失败：" + names);
    }
  }

  /**
   * 递归删除文件或目录
   * 
   * @param file 待删除的文件或目录
   * @return 删除成功时返回true
   */
  private boolean deleteRecursively(File file) {
    if (file == null || !file.exists()) {
      return true;
    }
    if (file.isDirectory()) {
      File[] children = file.listFiles();
      if (children != null) {
        for (File child : children) {
          if (!deleteRecursively(child)) { // 子项删除失败时不继续删除父目录
            return false;
          }
        }
      }
    }
    return file.delete();
  }

  /**
   * 右键菜单的"刷新"：重新加载当前目录，但保留选中的文件与"已单击项"状态
   */
  private void refreshCurrentDirectory() {
    this.cancelScheduledRename(); // 刷新时取消待执行的延迟改名
    List<File> selected = this.getSelectedFilesInView();
    File lastClicked = this.lastClickedFile;
    this.refreshTable(); // 重建文件列表，内部会清空选中状态与lastClickedFile
    if (!selected.isEmpty()) {
      this.restoreSelection(selected); // 恢复到刷新前选中的文件
    }
    File current = this.getSingleSelectedFile();
    if (current != null && current.equals(lastClicked)) {
      // 刷新前该项处于"已单击"状态时，刷新后仍保持单击一次即可改名
      this.lastClickedFile = current;
    }
    this.updateFilenameBySelection();
    this.updateContextMenuState(); // 选中状态恢复后再刷新菜单项的可用性
  }

  /**
   * 处理鼠标按下/释放事件。跨平台的标准右键、macOS的Control+Click都只在pressed或released
   * 阶段置位isPopupTrigger()（macOS在pressed，Windows在released），clicked阶段不置位，
   * 因此必须在此阶段弹出菜单。每次按下时重置序列标志，弹出后置位，供clicked阶段消费去重。
   * 
   * @param e 鼠标事件
   */
  private void onPopupMouse(MouseEvent e) {
    if (e.getID() == MouseEvent.MOUSE_PRESSED) {
      this.popupShownInSequence = false; // 新的点击序列开始
    }
    if (e.isPopupTrigger()) {
      this.showContextMenu(e);
      this.popupShownInSequence = true;
    }
  }

  /**
   * 消费"本次点击序列已弹出菜单"的标志，避免pressed/released与clicked阶段重复弹出。
   * 
   * @return 本次序列已弹出过菜单时返回true
   */
  private boolean consumePopupSequence() {
    if (!this.popupShownInSequence) {
      return false;
    }
    this.popupShownInSequence = false;
    return true;
  }

  /**
   * 判断是否为需弹出快捷菜单的事件。标准右键由isPopupTrigger()在pressed/released阶段识别；
   * macOS触摸板双指点击只在clicked阶段带BUTTON3且不置位isPopupTrigger()，故两者都要判断。
   * 
   * @param e 鼠标事件
   * @return 是快捷菜单事件时返回true
   */
  private boolean isPopupEvent(MouseEvent e) {
    return e.getButton() == MouseEvent.BUTTON3 || e.isPopupTrigger();
  }

  /**
   * 弹出右键快捷菜单。
   * 
   * @param e 鼠标事件
   * @return 已处理快捷菜单时返回true
   */
  private boolean showContextMenu(MouseEvent e) {
    if (!this.isPopupEvent(e)) {
      return false;
    }
    this.prepareContextMenu(e); // 先更新选中项与菜单状态
    this.contextMenu.show((Component) e.getSource(), e.getX(), e.getY());
    return true;
  }

  /**
   * 弹出菜单前的准备：右键点击未选中项时选中它，已选中项（含多选）保持原选中集合；
   * 同时清除单击改名记录并更新菜单状态。
   * 不依赖isPopupTrigger()，因为macOS触摸板双指点击时该方法返回false。
   * 
   * @param e 鼠标事件
   */
  private void prepareContextMenu(MouseEvent e) {
    File file = this.getFileAtPoint(e.getPoint(), e.getSource());
    if (file != null && !this.getSelectedFilesInView().contains(file)) {
      this.selectFile(file); // 仅右键点击未选中项时改为选中该项
      this.updateFilenameBySelection();
    }
    this.lastClickedFile = null;
    this.updateContextMenuState();
  }

  /**
   * 创建"列表"显示方式下的文件列表
   * 
   * @return 承载文件列表的滚动面板
   */
  private JScrollPane createListView() {
    this.listModel = new FileListModel(this.displayFiles);
    this.fileList = new JList<File>(this.listModel);
    this.fileList.setCellRenderer(new FileListRenderer());
    this.fileList.setFixedCellHeight(22);
    this.fileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    this.installViewHandlers(this.fileList);
    this.fileList.addListSelectionListener(new ListSelectionListener() {
      public void valueChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting() || refreshing) {
          return;
        }
        updateFilenameBySelection();
      }
    });
    JScrollPane scrList = new JScrollPane(this.fileList);
    scrList.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
    this.installViewportHandlers(scrList);
    return scrList;
  }

  /**
   * 创建"详细信息"显示方式下的文件表格
   * 
   * @return 承载文件表格的滚动面板
   */
  private JScrollPane createDetailView() {
    this.tableModel = new FileTableModel(this.displayFiles);
    this.table = new JTable(this.tableModel);
    this.table.setRowHeight(20);
    this.table.setShowGrid(false); // 不显示网格线
    this.table.setIntercellSpacing(new Dimension(0, 0));
    this.sorter = new TableRowSorter<FileTableModel>(this.tableModel);
    this.table.setRowSorter(this.sorter);
    this.initSorter();
    this.initTableColumns();
    this.installViewHandlers(this.table);
    this.table.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
      public void valueChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting() || refreshing) {
          return;
        }
        updateFilenameBySelection();
      }
    });
    JScrollPane scrTable = new JScrollPane(this.table);
    scrTable.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
    this.installViewportHandlers(scrTable);
    return scrTable;
  }

  /**
   * 为文件显示组件注册两种视图共用的监听：右键弹出、双击/回车激活、退格返回上级、导航键同步
   * 
   * @param view 文件显示组件（列表或表格）
   */
  private void installViewHandlers(JComponent view) {
    view.addMouseListener(new MouseAdapter() {
      public void mouseClicked(MouseEvent e) {
        onMouseClicked(e);
      }

      public void mousePressed(MouseEvent e) {
        onPopupMouse(e);
      }

      public void mouseReleased(MouseEvent e) {
        onPopupMouse(e);
      }
    });
    view.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "activate");
    view.getActionMap().put("activate", new javax.swing.AbstractAction() {
      private static final long serialVersionUID = 1L;

      public void actionPerformed(ActionEvent e) {
        activateSelectedRow();
      }
    });
    view.getInputMap().put(KeyStroke.getKeyStroke("BACK_SPACE"), "goUp");
    view.getActionMap().put("goUp", new javax.swing.AbstractAction() {
      private static final long serialVersionUID = 1L;

      public void actionPerformed(ActionEvent e) {
        goUp();
      }
    });
    this.addNavigationKeySync(view); // 方向键导航后同步"已单击项"
  }

  /**
   * 为滚动面板的视口注册右键监听。文件不足一屏时，表格/列表下方的空白区域属于JViewport，
   * 事件不会投递给JTable/JList，需在这里补上快捷菜单处理。
   * 
   * @param scrollPane 文件显示区的滚动面板
   */
  private void installViewportHandlers(JScrollPane scrollPane) {
    scrollPane.getViewport().addMouseListener(new MouseAdapter() {
      public void mouseClicked(MouseEvent e) {
        if (consumePopupSequence()) { // 已在pressed/released阶段弹出，避免重复
          return;
        }
        showContextMenu(e); // 空白处只有右键需要处理，左键不参与选中
      }

      public void mousePressed(MouseEvent e) {
        onPopupMouse(e);
      }

      public void mouseReleased(MouseEvent e) {
        onPopupMouse(e);
      }
    });
  }

  /**
   * 切换显示方式
   * 
   * @param listMode true为"列表"方式，false为"详细信息"方式
   */
  private void setViewMode(boolean listMode) {
    this.hideRenameField(); // 切换显示方式时结束就地改名
    List<File> selected = this.getSelectedFilesInView(); // 切换前记录当前选中的文件
    this.listMode = listMode;
    this.cardLayout.show(this.pnlViews, listMode ? CARD_LIST : CARD_DETAIL);
    if (this.btnListView != null) {
      this.btnListView.setSelected(listMode);
      this.btnDetailView.setSelected(!listMode);
    }
    this.sortDisplayFiles();
    this.refreshModels();
    this.restoreSelection(selected);
  }

  /**
   * 初始化排序器，默认目录在前、按名称升序排列
   */
  private void initSorter() {
    this.sorter.setComparator(0, NAME_COMPARATOR);
    this.sorter.setComparator(1, new Comparator<Long>() {
      public int compare(Long size1, Long size2) {
        return compareLong(size1 == null ? -1L : size1.longValue(),
            size2 == null ? -1L : size2.longValue());
      }
    });
    this.sorter.setComparator(2, new Comparator<Long>() {
      public int compare(Long date1, Long date2) {
        return compareLong(date1 == null ? 0L : date1.longValue(),
            date2 == null ? 0L : date2.longValue());
      }
    });
    this.sorter.setSortKeys(Arrays.asList(new RowSorter.SortKey(0, SortOrder.ASCENDING)));
  }

  /**
   * 设置表格各列的宽度与渲染器
   */
  private void initTableColumns() {
    JTableHeader tableHeader = this.table.getTableHeader();
    tableHeader.setReorderingAllowed(false);
    TableColumn column = this.table.getColumn(COLUMN_NAMES[0]);
    column.setPreferredWidth(320);
    column.setCellRenderer(new FileNameRenderer());
    column = this.table.getColumn(COLUMN_NAMES[1]);
    column.setPreferredWidth(110);
    column.setCellRenderer(new SizeRenderer());
    column = this.table.getColumn(COLUMN_NAMES[2]);
    column.setPreferredWidth(170);
    column.setCellRenderer(new DateRenderer());
  }

  /**
   * 创建左侧快速访问面板
   * 
   * @return 快速访问面板
   */
  private JPanel createPlacesPanel() {
    JPanel pnlPlaces = new JPanel();
    pnlPlaces.setLayout(new BoxLayout(pnlPlaces, BoxLayout.Y_AXIS));
    pnlPlaces.setBorder(BorderFactory.createTitledBorder("快速访问"));
    pnlPlaces.setFocusable(false); // 快速访问面板不参与焦点切换
    this.placeButtons = new ArrayList<JToggleButton>();
    this.placeDirectories = new ArrayList<File>();
    String home = System.getProperty("user.home");
    // "计算机"显示文件系统的根目录：macOS/Linux为"/"，Windows为C、D等磁盘分区
    // 不使用ButtonGroup：快速访问允许全部不选中（当前目录不属于任何快捷项时）
    this.addPlaceButton(pnlPlaces, COMPUTER_NAME, null);
    this.addPlaceButton(pnlPlaces, "主目录", new File(home));
    this.addPlaceButton(pnlPlaces, "桌面", new File(home, "Desktop"));
    return pnlPlaces;
  }

  /**
   * 向快速访问面板添加一个目录按钮（可显示选中状态）
   * 
   * @param pnlPlaces 快速访问面板
   * @param name 按钮名称
   * @param directory 按钮对应的目录，为null时表示"计算机"
   */
  private void addPlaceButton(JPanel pnlPlaces, String name, final File directory) {
    if (directory != null && !directory.isDirectory()) {
      return;
    }
    JToggleButton button = new JToggleButton(name);
    button.setHorizontalAlignment(SwingConstants.CENTER); // 文字居中
    button.setAlignmentX(Component.CENTER_ALIGNMENT);
    button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
    button.setFocusable(false); // 快速访问按钮不参与焦点切换
    button.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        // 当前已处于该快捷项对应目录时，仅恢复按钮的选中态即可。
        // 不重新导航，避免showDirectory()->selectFirstItem()把当前选中项重置为第一个文件
        boolean alreadyHere = directory == null
            ? computerMode
            : (!computerMode && directory.equals(currentDirectory));
        if (alreadyHere) {
          updatePlaceButtonsState();
          return;
        }
        if (directory == null) { // 进入"计算机"视图
          navigateToComputer();
        } else {
          navigate(directory, false);
        }
        updatePlaceButtonsState(); // 点击后立即同步选中状态
      }
    });
    this.placeButtons.add(button);
    this.placeDirectories.add(directory);
    pnlPlaces.add(button);
    pnlPlaces.add(Box.createVerticalStrut(2));
  }

  /**
   * 同步快速访问按钮的选中状态：当前目录与某个快速访问项相同则选中它
   */
  private void updatePlaceButtonsState() {
    if (this.placeButtons == null || this.placeDirectories == null) {
      return;
    }
    for (int i = 0; i < this.placeButtons.size(); i++) {
      JToggleButton button = this.placeButtons.get(i);
      File directory = this.placeDirectories.get(i);
      boolean selected;
      if (directory == null) { // "计算机"项对应计算机视图
        selected = this.computerMode;
      } else {
        selected = !this.computerMode && directory.equals(this.currentDirectory);
      }
      button.setSelected(selected);
    }
  }

  /**
   * 创建底部面板，包含文件名输入框、过滤器下拉框和按钮
   * 
   * @param approveText 确认按钮的文字
   * @return 底部面板
   */
  private JPanel createBottomPanel(String approveText) {
    JPanel pnlBottom = new JPanel(new BorderLayout(4, 6));
    JPanel pnlInput = new JPanel(new GridBagLayout()); // 两行共用同一标签列，输入框左边缘对齐
    JLabel lblFile = new JLabel("文件名：");
    JLabel lblType = new JLabel("文件类型：");
    Dimension labelSize = lblType.getPreferredSize(); // 以较宽的标签作为标签列宽
    lblFile.setPreferredSize(labelSize);
    lblType.setPreferredSize(labelSize);
    this.filenameField = new JTextField();
    this.fixInputHeight(this.filenameField); // 与项目其他页面统一控件高度
    this.filenameField.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        onConfirm();
      }
    });
    this.filterCombo = new JComboBox<FileFilter>();
    this.fixInputHeight(this.filterCombo);
    this.filterCombo.setRenderer(new DefaultListCellRenderer() {
      private static final long serialVersionUID = 1L;

      public Component getListCellRendererComponent(JList<?> list, Object value,
          int index, boolean isSelected, boolean cellHasFocus) {
        super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
        if (value instanceof FileFilter) {
          String description = ((FileFilter) value).getDescription();
          setText(description == null ? "" : description);
        }
        return this;
      }
    });
    this.filterCombo.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        if (refreshing) {
          return;
        }
        Object selectedItem = filterCombo.getSelectedItem();
        if (selectedItem instanceof FileFilter) {
          setFileFilter((FileFilter) selectedItem);
        }
      }
    });
    this.btnApprove = new BaseButton(approveText);
    this.fixDialogButton(this.btnApprove); // 统一高度，并适度加宽
    this.btnApprove.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        onConfirm();
      }
    });
    BaseButton btnCancel = new BaseButton("取消");
    this.fixDialogButton(btnCancel);
    btnCancel.addActionListener(new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        cancelSelection();
      }
    });
    GridBagConstraints gbcInput = new GridBagConstraints();
    gbcInput.insets = new Insets(0, 0, 4, 4);
    gbcInput.gridx = 0;
    gbcInput.gridy = 0;
    gbcInput.weightx = 0;
    gbcInput.anchor = GridBagConstraints.WEST;
    pnlInput.add(lblFile, gbcInput);
    gbcInput.gridx = 1;
    gbcInput.weightx = 1;
    gbcInput.fill = GridBagConstraints.HORIZONTAL;
    pnlInput.add(this.filenameField, gbcInput);
    gbcInput.gridx = 2; // 确认按钮：紧跟文件名输入框
    gbcInput.weightx = 0;
    gbcInput.fill = GridBagConstraints.NONE;
    gbcInput.insets = new Insets(0, 4, 4, 0);
    pnlInput.add(this.btnApprove, gbcInput);
    gbcInput.gridx = 0;
    gbcInput.gridy = 1;
    gbcInput.weightx = 0;
    gbcInput.fill = GridBagConstraints.NONE;
    gbcInput.insets = new Insets(0, 0, 0, 4);
    pnlInput.add(lblType, gbcInput);
    gbcInput.gridx = 1;
    gbcInput.weightx = 1;
    gbcInput.fill = GridBagConstraints.HORIZONTAL;
    gbcInput.insets = new Insets(0, 0, 0, 4);
    pnlInput.add(this.filterCombo, gbcInput);
    gbcInput.gridx = 2; // 取消按钮：紧跟文件类型下拉框
    gbcInput.weightx = 0;
    gbcInput.fill = GridBagConstraints.NONE;
    gbcInput.insets = new Insets(0, 4, 0, 0);
    pnlInput.add(btnCancel, gbcInput);
    pnlBottom.add(pnlInput, BorderLayout.CENTER);
    return pnlBottom;
  }

  /**
   * 在当前目录中新建一个文件夹，并立即进入就地改名状态
   */
  private void createNewFolder() {
    this.commitRename(); // 若正在改名，先提交当前修改
    if (this.currentDirectory == null || !this.currentDirectory.canWrite()) {
      this.showTip("当前目录不可写入，无法新建文件夹！");
      return;
    }
    File folder = this.buildNewFolder();
    if (folder == null) {
      this.showTip("新建文件夹失败，请检查目录权限！");
      return;
    }
    this.refreshTable(); // 使新建的文件夹出现在列表中
    this.selectFile(folder);
    this.startRename(folder);
  }

  /**
   * 在当前目录中创建一个名称不重复的空文件夹
   * 
   * @return 创建成功的文件夹，失败时返回null
   */
  private File buildNewFolder() {
    String baseName = "新建文件夹";
    for (int i = 1; i <= 999; i++) {
      String name = (i == 1) ? baseName : baseName + " (" + i + ")";
      File folder = new File(this.currentDirectory, name);
      if (folder.exists()) { // 名称已被占用，尝试下一个
        continue;
      }
      return folder.mkdir() ? folder : null;
    }
    return null;
  }

  /**
   * 在当前视图中选中指定的文件
   * 
   * @param file 欲选中的文件
   */
  private void selectFile(File file) {
    if (file == null) {
      return;
    }
    this.refreshing = true;
    if (this.listMode) {
      int index = this.indexOfFile(file);
      if (index >= 0) {
        this.fileList.setSelectedIndex(index);
        this.fileList.ensureIndexIsVisible(index);
      }
    } else {
      int row = this.rowOfFile(file);
      if (row >= 0) {
        this.table.setRowSelectionInterval(row, row);
        this.table.scrollRectToVisible(this.table.getCellRect(row, 0, true));
      }
    }
    this.refreshing = false;
    this.updateContextMenuState();
  }

  /**
   * 在指定文件的单元格上显示就地改名输入框
   * 
   * @param file 欲改名的文件
   */
  private void startRename(File file) {
    if (file == null || this.renameField == null) {
      return;
    }
    Rectangle rect = this.getCellBoundsFor(file);
    if (rect == null) { // 当前视图中看不到该项时不进入改名状态
      return;
    }
    this.renamingFile = file;
    this.renameField.setText(file.getName());
    // 显示与文件正常渲染时一致的系统图标
    this.renameIconLabel.setIcon(scaleIcon(
        FileSystemView.getFileSystemView().getSystemIcon(file)));
    this.renamePanel.setBounds(rect.x, rect.y, Math.max(rect.width, 120), rect.height);
    this.renameField.setVisible(true); // 面板可见的同时，输入框本身也必须可见
    this.renamePanel.setVisible(true);
    this.pnlLayered.moveToFront(this.renamePanel);
    if (this.dialog != null) { // 改名期间取消默认按钮，避免回车既改名又关闭对话框
      this.dialog.getRootPane().setDefaultButton(null);
    }
    this.renameField.requestFocusInWindow();
    this.renameField.selectAll();
  }

  /**
   * 提交就地改名输入框中的名称
   */
  private void commitRename() {
    final File source = this.renamingFile;
    if (source == null || this.renameField == null) {
      return;
    }
    String newName = this.renameField.getText().trim();
    this.hideRenameField();
    if (Util.isTextEmpty(newName) || newName.equals(source.getName())) { // 未修改时直接结束
      return;
    }
    if (newName.indexOf('/') >= 0 || newName.indexOf('\\') >= 0) {
      this.showTip("名称中不能包含路径分隔符！");
      this.reopenRename(source, newName);
      return;
    }
    File target = new File(source.getParentFile(), newName);
    if (target.exists()) { // 同名文件已存在
      this.showTip("“" + newName + "” 已存在，请使用其他名称！");
      this.reopenRename(source, newName);
      return;
    }
    if (!source.renameTo(target)) { // 重命名失败
      this.showTip("重命名失败，请检查名称是否合法或是否具有权限！");
      this.reopenRename(source, newName);
      return;
    }
    this.refreshTable();
    this.selectFile(target);
  }

  /**
   * 重新打开就地改名输入框，并保留用户已输入的名称
   * 
   * @param file 欲改名的文件
   * @param name 用户已输入的名称
   */
  private void reopenRename(File file, String name) {
    this.startRename(file);
    if (this.renamingFile != null && this.renameField != null) {
      this.renameField.setText(name);
      this.renameField.selectAll();
    }
  }

  /**
   * 放弃就地改名，保留原有名称
   */
  private void cancelRename() {
    this.hideRenameField();
    // ESC取消改名后，把焦点还给文件显示区，避免落到路径下拉框等其它组件
    final Component view = this.getActiveView();
    if (view != null) {
      SwingUtilities.invokeLater(new Runnable() {
        public void run() {
          view.requestFocusInWindow();
        }
      });
    }
  }

  /**
   * 隐藏就地改名输入框
   */
  private void hideRenameField() {
    this.renamingFile = null;
    if (this.renamePanel != null && this.renamePanel.isVisible()) {
      this.renamePanel.setVisible(false);
    }
    if (this.renameField != null && this.renameField.isVisible()) {
      this.renameField.setVisible(false); // 保持输入框自身可见标志与面板一致
    }
    if (this.dialog != null && this.btnApprove != null) { // 恢复默认按钮
      this.dialog.getRootPane().setDefaultButton(this.btnApprove);
    }
  }

  /**
   * 获取指定文件单元格的区域（相对于叠加容器的坐标），不可见时返回null
   * 
   * @param file 指定的文件
   * @return 单元格区域，不可见时返回null
   */
  private Rectangle getCellBoundsFor(File file) {
    if (this.pnlLayered == null || file == null) {
      return null;
    }
    if (this.listMode && this.fileList != null) {
      int index = this.indexOfFile(file);
      if (index < 0) {
        return null;
      }
      Rectangle rect = this.fileList.getCellBounds(index, index);
      return rect == null ? null : SwingUtilities.convertRectangle(this.fileList, rect,
          this.pnlLayered);
    }
    if (this.table != null) {
      int row = this.rowOfFile(file);
      if (row < 0) {
        return null;
      }
      return SwingUtilities.convertRectangle(this.table, this.table.getCellRect(row, 0, true),
          this.pnlLayered);
    }
    return null;
  }

  /**
   * 获取指定文件在列表中的下标，未找到时返回-1
   * 
   * @param file 指定的文件
   * @return 列表中的下标，未找到时返回-1
   */
  private int indexOfFile(File file) {
    if (this.listModel == null) {
      return -1;
    }
    for (int i = 0; i < this.listModel.getSize(); i++) {
      if (file.equals(this.listModel.getElementAt(i))) {
        return i;
      }
    }
    return -1;
  }

  /**
   * 获取指定文件在表格中的行号，未找到时返回-1
   * 
   * @param file 指定的文件
   * @return 表格中的行号，未找到时返回-1
   */
  private int rowOfFile(File file) {
    if (this.table == null) {
      return -1;
    }
    for (int i = 0; i < this.table.getRowCount(); i++) {
      if (file.equals(this.tableModel.getFileAt(this.table.convertRowIndexToModel(i)))) {
        return i;
      }
    }
    return -1;
  }

  /**
   * 获取当前正在使用的文件显示组件
   * 
   * @return 列表方式返回文件列表，详细信息方式返回文件表格
   */
  private Component getActiveView() {
    if (this.listMode && this.fileList != null) {
      return this.fileList;
    }
    return this.table;
  }

  /**
   * 获取弹窗应使用的父组件。CustomFileChooser自身不会被加入窗口层级，
   * 直接传this会使弹窗在多屏环境下显示到主屏幕，返回实际的对话框可保证跟随所在屏幕。
   * 
   * @return 弹窗父组件，不为null
   */
  protected Component getDialogParent() {
    if (this.dialog != null) { // 优先使用实际显示的文件选择窗口
      return this.dialog;
    }
    Component view = this.getActiveView(); // 尚未创建窗口时的兜底
    if (view != null) {
      return view;
    }
    return JOptionPane.getRootFrame();
  }

  /**
   * 弹出提示信息
   * 
   * @param message 提示内容
   */
  private void showTip(String message) {
    JOptionPane.showMessageDialog(this.getDialogParent(), message, Util.SOFTWARE,
        JOptionPane.CANCEL_OPTION);
  }

  /**
   * 用户点击确认按钮或按下回车键时调用此方法
   */
  private void onConfirm() {
    if (this.directorySelectionMode) { // 只选目录模式：直接返回当前所在目录
      this.selectedFile = this.currentDirectory;
      this.selectedFiles = this.currentDirectory == null
          ? new File[0] : new File[] { this.currentDirectory };
      this.approveSelection();
      return;
    }
    String inputName = this.filenameField.getText().trim();
    // 保存模式下，文件名输入框已有内容时一律以输入框为准：
    // 输入的名称是已存在的目录时进入该目录，否则按输入的文件名确认保存，
    // 都不受视图中当前选中项的影响
    if (this.saveMode && !Util.isTextEmpty(inputName)) {
      File inputTarget = new File(this.currentDirectory, inputName);
      if (inputTarget.isDirectory()) {
        this.navigate(inputTarget, false); // 进入输入的目录，而不是选中的目录
      } else {
        this.applyInputToSelection(); // 根据输入框更新选中结果
        this.approveSelection();
      }
      return;
    }
    // 打开模式（或保存模式下输入框为空）：视图中恰好选中一个目录时，
    // 点击"打开/确认"应进入该目录，而不是当作文件确认
    if (!this.computerMode) {
      List<File> viewFiles = this.getSelectedFilesInView();
      if (viewFiles.size() == 1 && viewFiles.get(0).isDirectory()) {
        this.navigate(viewFiles.get(0), false);
        return;
      }
    }
    this.applyInputToSelection(); // 先根据输入框和表格更新选中结果
    this.approveSelection();
  }

  /**
   * 根据文件名输入框和当前选中状态更新选中的文件
   */
  private void applyInputToSelection() {
    if (this.computerMode) { // "计算机"视图下不能确认选择
      this.selectedFile = null;
      this.selectedFiles = new File[0];
      return;
    }
    List<File> viewFiles = this.getSelectedFilesInView();
    if (viewFiles.size() > 1) { // 多选时以选中的多个文件为准
      List<File> files = new ArrayList<File>();
      for (File file : viewFiles) {
        if (file.isFile()) {
          files.add(file);
        }
      }
      this.selectedFile = files.isEmpty() ? null : files.get(0);
      this.selectedFiles = files.toArray(new File[files.size()]);
      return;
    }
    String name = this.filenameField.getText().trim();
    if (!Util.isTextEmpty(name)) { // 输入框有内容时以其为准
      this.selectedFile = new File(this.currentDirectory, name);
      this.selectedFiles = new File[] { this.selectedFile };
      return;
    }
    if (viewFiles.size() == 1 && viewFiles.get(0).isFile()) {
      this.selectedFile = viewFiles.get(0);
    } else {
      this.selectedFile = null;
    }
    this.selectedFiles = (this.selectedFile == null) ? new File[0]
        : new File[] { this.selectedFile };
  }

  /**
   * 双击或按回车键激活当前选中的项
   */
  private void activateSelectedRow() {
    this.cancelScheduledRename(); // 双击到达时取消"再次单击改名"的定时器
    this.lastClickedFile = null;
    File file = this.getSingleSelectedFile();
    if (file == null) {
      return;
    }
    if (file.isDirectory()) { // 目录则进入
      this.navigate(file, false);
    } else {
      this.filenameField.setText(file.getName());
      this.onConfirm();
    }
  }

  /**
   * 文件显示区域的单击事件：第一次单击选中，已选中的项再次单击时进入就地改名
   * 
   * @param e 鼠标事件
   */
  private void onMouseClicked(MouseEvent e) {
    // 标准右键、macOS Control+Click 已在pressed/released阶段弹出菜单，这里消费标志后
    // 直接返回，避免重复弹出，也避免落入单击逻辑触发改名
    if (this.consumePopupSequence()) {
      return;
    }
    // 触摸板双指点击：clicked阶段带BUTTON3但isPopupTrigger()不置位，在此补弹菜单
    if (this.showContextMenu(e)) {
      return;
    }
    if (e.getClickCount() == 2) { // 双击进入目录或选择文件
      this.activateSelectedRow();
    } else if (e.getClickCount() == 1) {
      this.onSingleClick(e);
    }
  }

  /**
   * 处理单击事件：已选中的项再次单击时进入就地改名状态
   * 
   * @param e 鼠标事件
   */
  private void onSingleClick(MouseEvent e) {
    if (SwingUtilities.isRightMouseButton(e) || SwingUtilities.isMiddleMouseButton(e)) {
      this.lastClickedFile = null;
      return;
    }
    File file = this.getFileAtPoint(e.getPoint(), e.getSource());
    if (file == null) {
      this.lastClickedFile = null;
      return;
    }
    if (file.equals(this.lastClickedFile)) {
      // 再次单击同一项：延迟进入改名，以便区分双击——双击的第二下会取消该定时器
      this.lastClickedFile = null;
      this.scheduleRename(file);
    } else { // 第一次单击，仅记录
      this.lastClickedFile = file;
    }
  }

  /**
   * 为文件显示区添加导航键同步：方向键移动选中项后，把新选中项记为"已单击项"，
   * 使其与鼠标单击选中项的行为一致——再次单击该项即可进入改名
   * 
   * @param comp 文件显示组件（列表或表格）
   */
  private void addNavigationKeySync(JComponent comp) {
    comp.addKeyListener(new KeyAdapter() {
      public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN
            || code == KeyEvent.VK_HOME || code == KeyEvent.VK_END) {
          File file = getSingleSelectedFile();
          if (file != null) {
            lastClickedFile = file;
          }
        }
      }
    });
  }

  /**
   * 延迟进入改名状态。定时器在双击间隔后触发；若期间发生双击则被取消
   * 
   * @param file 待改名的文件
   */
  private void scheduleRename(final File file) {
    this.cancelScheduledRename();
    this.renameTimer = new javax.swing.Timer(400, new ActionListener() {
      public void actionPerformed(ActionEvent e) {
        renameTimer = null;
        tryStartRename(file);
      }
    });
    this.renameTimer.setRepeats(false);
    this.renameTimer.start();
  }

  /**
   * 取消尚未触发的延迟改名（双击、导航、关闭对话框时调用）
   */
  private void cancelScheduledRename() {
    if (this.renameTimer != null) {
      this.renameTimer.stop();
      this.renameTimer = null;
    }
  }

  /**
   * 获取鼠标点击位置对应的文件，无效位置时返回null
   * 
   * @param point 点击位置
   * @param source 事件来源组件
   * @return 对应的文件，无效位置时返回null
   */
  private File getFileAtPoint(Point point, Object source) {
    if (source == this.table) {
      int row = this.table.rowAtPoint(point);
      if (row < 0) {
        return null;
      }
      return this.tableModel.getFileAt(this.table.convertRowIndexToModel(row));
    } else if (source == this.fileList) {
      int index = this.fileList.locationToIndex(point);
      if (index < 0 || index >= this.listModel.getSize()) {
        return null;
      }
      Rectangle rect = this.fileList.getCellBounds(index, index);
      if (rect == null || !rect.contains(point)) { // 点击位置超出实际单元格时无效
        return null;
      }
      return this.listModel.getElementAt(index);
    }
    return null;
  }

  /**
   * 尝试进入就地改名状态，没有编辑权限时不进入
   * 
   * @param file 欲改名的文件
   */
  private void tryStartRename(File file) {
    if (this.computerMode || this.currentDirectory == null) { // "计算机"视图中的磁盘不可改名
      return;
    }
    if (!this.currentDirectory.canWrite()) { // 没有编辑权限时不进入改名状态
      return;
    }
    this.commitRename(); // 若有正在进行的改名则先提交
    this.startRename(file);
  }

  /**
   * 获取当前视图中唯一选中的文件，未选中或选中多项时返回null
   * 
   * @return 唯一选中的文件，未选中或选中多项时返回null
   */
  private File getSingleSelectedFile() {
    if (this.fileList == null) {
      return null;
    }
    if (this.listMode) {
      int index = this.fileList.getSelectedIndex();
      return index < 0 ? null : this.listModel.getElementAt(index);
    }
    int row = this.table.getSelectedRow();
    if (row < 0) {
      return null;
    }
    return this.tableModel.getFileAt(this.table.convertRowIndexToModel(row));
  }

  /**
   * 获取当前视图中选中的所有文件
   * 
   * @return 当前视图中选中的所有文件
   */
  private List<File> getSelectedFilesInView() {
    List<File> files = new ArrayList<File>();
    if (this.fileList == null) {
      return files;
    }
    if (this.listMode) {
      for (int index : this.fileList.getSelectedIndices()) {
        File file = this.listModel.getElementAt(index);
        if (file != null) {
          files.add(file);
        }
      }
    } else {
      for (int row : this.table.getSelectedRows()) {
        File file = this.tableModel.getFileAt(this.table.convertRowIndexToModel(row));
        if (file != null) {
          files.add(file);
        }
      }
    }
    return files;
  }

  /**
   * 在当前视图中恢复选中的文件
   * 
   * @param wanted 欲选中的文件集合
   */
  private void restoreSelection(List<File> wanted) {
    if (wanted == null || wanted.isEmpty() || this.fileList == null) {
      return;
    }
    this.refreshing = true;
    if (this.listMode) {
      int[] indices = new int[this.listModel.getSize()];
      int count = 0;
      for (int i = 0; i < this.listModel.getSize(); i++) {
        if (wanted.contains(this.listModel.getElementAt(i))) {
          indices[count++] = i;
        }
      }
      if (count > 0) {
        this.fileList.setSelectedIndices(Arrays.copyOf(indices, count));
        this.fileList.ensureIndexIsVisible(indices[0]);
      }
    } else {
      int firstRow = -1;
      for (int i = 0; i < this.table.getRowCount(); i++) {
        File file = this.tableModel.getFileAt(this.table.convertRowIndexToModel(i));
        if (file != null && wanted.contains(file)) {
          this.table.addRowSelectionInterval(i, i);
          if (firstRow < 0) {
            firstRow = i;
          }
        }
      }
      if (firstRow >= 0) {
        this.table.scrollRectToVisible(this.table.getCellRect(firstRow, 0, true));
      }
    }
    this.refreshing = false;
  }

  /**
   * 设置两种显示方式的选中模式
   * 
   * @param mode 选中模式
   */
  private void applySelectionMode(int mode) {
    if (this.table != null) {
      this.table.getSelectionModel().setSelectionMode(mode);
    }
    if (this.fileList != null) {
      this.fileList.setSelectionMode(mode);
    }
  }

  /**
   * "确认"操作的默认方法，子类可重写以增加校验逻辑
   */
  public void approveSelection() {
    this.dialogResult = APPROVE_OPTION;
    this.dialog.setVisible(false);
  }

  /**
   * "取消"操作的默认方法，子类可重写以增加清理逻辑
   */
  public void cancelSelection() {
    this.dialogResult = CANCEL_OPTION;
    this.dialog.setVisible(false);
  }

  /**
   * 后退至上一个访问过的目录
   */
  private void goBack() {
    if (this.backStack.isEmpty()) {
      return;
    }
    File file = this.backStack.remove(this.backStack.size() - 1);
    this.forwardStack.add(this.currentDirectory);
    this.showDirectory(file);
  }

  /**
   * 前进至下一个访问过的目录
   */
  private void goForward() {
    if (this.forwardStack.isEmpty()) {
      return;
    }
    File file = this.forwardStack.remove(this.forwardStack.size() - 1);
    this.backStack.add(this.currentDirectory);
    this.showDirectory(file);
  }

  /**
   * 返回上级目录；根目录没有上级，定位到"计算机"视图
   */
  private void goUp() {
    if (this.computerMode || this.currentDirectory == null) {
      return;
    }
    File parent = this.currentDirectory.getParentFile();
    if (parent != null && parent.isDirectory()) {
      this.navigate(parent, false);
    } else { // 根目录（如/、C:/）没有父目录
      this.navigateToComputer();
    }
  }

  /**
   * 进入"计算机"视图，显示文件系统的根目录（磁盘分区）
   */
  private void navigateToComputer() {
    if (this.computerMode) {
      return;
    }
    this.backStack.add(this.currentDirectory);
    this.forwardStack.clear();
    this.showDirectory(null);
  }

  /**
   * 导航至指定目录
   * 
   * @param directory 目标目录
   * @param force 是否强制刷新，为true时不改变导航历史
   */
  private void navigate(File directory, boolean force) {
    if (directory == null || !directory.isDirectory()) {
      directory = new File(System.getProperty("user.home"));
    }
    if (!force && !directory.equals(this.currentDirectory)) {
      this.backStack.add(this.currentDirectory);
      this.forwardStack.clear();
    }
    this.showDirectory(directory);
  }

  /**
   * 显示指定的目录，directory为null时显示"计算机"视图（磁盘根目录）
   * 
   * @param directory 目标目录
   */
  private void showDirectory(File directory) {
    this.cancelScheduledRename(); // 切换目录时取消待执行的延迟改名
    this.computerMode = (directory == null);
    this.currentDirectory = directory;
    this.updatePlaceButtonsState(); // 同步快速访问的选中状态
    this.refreshTable();
    this.selectFirstItem(); // 切换目录后默认选中第一个文件，不保留旧目录的选中项
  }

  /**
   * 清除旧目录残留的选中状态，并默认选中当前目录中的第一个文件
   */
  private void selectFirstItem() {
    if (this.fileList == null || this.table == null) {
      return;
    }
    this.refreshing = true;
    this.fileList.clearSelection();
    this.table.clearSelection();
    File chosen = null;
    if (this.listMode && this.listModel.getSize() > 0) {
      chosen = this.listModel.getElementAt(0);
      this.fileList.setSelectedIndex(0);
      this.fileList.ensureIndexIsVisible(0);
    } else if (!this.listMode && this.table.getRowCount() > 0) {
      chosen = this.tableModel.getFileAt(this.table.convertRowIndexToModel(0));
      this.table.setRowSelectionInterval(0, 0);
      this.table.scrollRectToVisible(this.table.getCellRect(0, 0, true));
    }
    this.refreshing = false;
    // 默认选中的第一项也记为"已单击项"：它已处于选中状态，单击一次即应进入改名
    this.lastClickedFile = chosen;
    // 已有文件名（例如保存时预置的文件名）时不覆盖
    if (chosen != null && chosen.isFile() && Util.isTextEmpty(this.filenameField.getText().trim())) {
      this.filenameField.setText(chosen.getName());
    }
  }

  /**
   * 重新加载当前目录下的文件列表
   */
  private void refreshTable() {
    this.hideRenameField(); // 目录或过滤条件变化时结束就地改名
    this.lastClickedFile = null;
    this.refreshing = true;
    this.rebuildDisplayFiles();
    this.refreshModels();
    this.refreshPathCombo();
    this.updateNavigationButtons();
    this.refreshFilterCombo();
    this.refreshing = false;
  }

  /**
   * 根据当前目录、过滤器和隐藏设置重建待显示的文件集合
   */
  private void rebuildDisplayFiles() {
    this.displayFiles.clear();
    if (this.computerMode) { // "计算机"视图显示所有磁盘根目录
      File[] roots = File.listRoots();
      if (roots != null) {
        this.displayFiles.addAll(Arrays.asList(roots));
      }
      this.sortDisplayFiles();
      return;
    }
    File[] files = this.currentDirectory.listFiles();
    if (files != null) {
      for (File file : files) {
        if (this.directorySelectionMode && !file.isDirectory()) { // 只选目录模式：过滤掉普通文件
          continue;
        }
        if (!this.showHiddenFiles && file.isHidden()) { // 默认不显示隐藏文件
          continue;
        }
        if (!this.directorySelectionMode && this.fileFilter != null
            && !this.fileFilter.accept(file)) { // 只选目录模式不受文件类型过滤影响
          continue;
        }
        this.displayFiles.add(file);
      }
    }
    this.sortDisplayFiles();
  }

  /**
   * 按详细信息方式当前的排序规则对文件集合排序，使两种显示方式顺序一致
   */
  private void sortDisplayFiles() {
    if (this.displayFiles.isEmpty()) {
      return;
    }
    Comparator<File> comparator = NAME_COMPARATOR;
    boolean reverse = false;
    if (this.sorter != null) {
      List<? extends RowSorter.SortKey> sortKeys = this.sorter.getSortKeys();
      if (sortKeys != null && !sortKeys.isEmpty()) {
        RowSorter.SortKey sortKey = sortKeys.get(0);
        comparator = this.getComparatorForColumn(sortKey.getColumn());
        reverse = SortOrder.DESCENDING.equals(sortKey.getSortOrder());
      }
    }
    if (reverse) {
      Collections.sort(this.displayFiles, Collections.reverseOrder(comparator));
    } else {
      Collections.sort(this.displayFiles, comparator);
    }
  }

  /**
   * 获取指定列对应的文件比较器
   * 
   * @param column 列号
   * @return 对应的文件比较器
   */
  private Comparator<File> getComparatorForColumn(int column) {
    if (column == 1) {
      return SIZE_COMPARATOR;
    } else if (column == 2) {
      return DATE_COMPARATOR;
    }
    return NAME_COMPARATOR;
  }

  /**
   * 通知两种显示方式的数据模型刷新
   */
  private void refreshModels() {
    if (this.tableModel != null) {
      this.tableModel.fireTableDataChanged();
    }
    if (this.listModel != null) {
      this.listModel.refresh();
    }
  }

  /**
   * 刷新路径下拉列表：第一项为当前目录，向下逐级列出父目录直到根目录，最后是"计算机"
   */
  private void refreshPathCombo() {
    javax.swing.DefaultComboBoxModel<Object> comboModel = new javax.swing.DefaultComboBoxModel<Object>();
    if (this.computerMode) { // "计算机"视图
      comboModel.addElement(COMPUTER_NAME);
    } else {
      File directory = this.currentDirectory;
      comboModel.addElement(directory); // 第一项为当前目录，仅显示目录名
      File parent = directory.getParentFile();
      while (parent != null) { // 逐级向上列出父目录，直到根目录
        comboModel.addElement(parent);
        parent = parent.getParentFile();
      }
      comboModel.addElement(COMPUTER_NAME); // 根目录的上一级为"计算机"
    }
    this.pathCombo.setModel(comboModel);
    this.pathCombo.setSelectedIndex(0);
  }

  /**
   * 更新"后退"、"前进"、"上级目录"与"新建文件夹"按钮的可用状态
   */
  private void updateNavigationButtons() {
    this.btnBack.setEnabled(!this.backStack.isEmpty());
    this.btnForward.setEnabled(!this.forwardStack.isEmpty());
    // 根目录（parent为null）时上级按钮也可用，点击后定位到"计算机"视图
    this.btnUp.setEnabled(!this.computerMode && this.currentDirectory != null);
    // 当前目录不可写（或处于"计算机"视图）时，新建文件夹按钮置灰
    this.btnNewFolder.setEnabled(!this.computerMode && this.currentDirectory != null
        && this.currentDirectory.canWrite());
    this.updateContextMenuState();
  }

  /**
   * 刷新过滤器下拉框，使其与当前过滤器状态一致
   */
  private void refreshFilterCombo() {
    this.refreshing = true;
    javax.swing.DefaultComboBoxModel<FileFilter> comboModel =
        new javax.swing.DefaultComboBoxModel<FileFilter>();
    for (FileFilter filter : this.choosableFilters) {
      comboModel.addElement(filter);
    }
    comboModel.addElement(this.acceptAllFileFilter);
    this.filterCombo.setModel(comboModel);
    FileFilter current = this.fileFilter == null ? this.acceptAllFileFilter : this.fileFilter;
    this.filterCombo.setSelectedItem(current);
    this.refreshing = false;
  }

  /**
   * 根据当前选中项更新文件名输入框
   */
  private void updateFilenameBySelection() {
    this.updateContextMenuState(); // 选中项变化时同步右键菜单的可用状态
    List<File> selected = this.getSelectedFilesInView();
    if (selected.size() == 1 && selected.get(0).isFile()) { // 多选或未选中时不更新文件名
      this.filenameField.setText(selected.get(0).getName());
    }
  }

  /**
   * 获取当前选中的文件
   * 
   * @return 当前选中的文件
   */
  public File getSelectedFile() {
    return this.selectedFile;
  }

  /**
   * 设置欲选中的文件
   * 
   * @param file 欲选中的文件
   */
  public void setSelectedFile(File file) {
    this.selectedFile = file;
    this.selectedFiles = (file == null) ? new File[0] : new File[] { file };
    if (this.filenameField != null) {
      this.filenameField.setText(file == null ? "" : file.getName());
    }
  }

  /**
   * 获取当前选中的多个文件
   * 
   * @return 当前选中的多个文件
   */
  public File[] getSelectedFiles() {
    return this.selectedFiles == null ? new File[0] : this.selectedFiles.clone();
  }

  /**
   * 设置是否允许选择多个文件
   * 
   * @param enabled 是否允许
   */
  public void setMultiSelectionEnabled(boolean enabled) {
    this.multiSelectionEnabled = enabled;
  }

  /**
   * 设置是否隐藏隐藏文件。为兼容JFileChooser的语义，参数true表示隐藏
   * 
   * @param enabled true表示隐藏隐藏文件，false表示显示
   */
  public void setFileHidingEnabled(boolean enabled) {
    this.setShowHiddenFiles(!enabled);
  }

  /**
   * 设置是否显示隐藏文件
   * 
   * @param show true表示显示，false表示隐藏
   */
  public void setShowHiddenFiles(boolean show) {
    this.showHiddenFiles = show;
    if (this.mnuShowHidden != null) {
      this.mnuShowHidden.setSelected(show);
    }
    if (this.tableModel != null) {
      this.refreshTable();
    }
  }

  /**
   * 获取当前是否显示隐藏文件
   * 
   * @return 显示隐藏文件时返回true
   */
  public boolean isShowHiddenFiles() {
    return this.showHiddenFiles;
  }

  /**
   * 设置对话框标题
   * 
   * @param title 对话框标题
   */
  public void setDialogTitle(String title) {
    this.dialogTitle = title == null ? "" : title;
    if (this.dialog != null) {
      this.dialog.setTitle(this.getDialogTitle());
    }
  }

  /**
   * 设置未调用setDialogTitle时使用的默认标题（由打开/保存模式决定）
   * 
   * @param title 默认标题
   */
  public void setDefaultDialogTitle(String title) {
    this.defaultDialogTitle = title == null ? "" : title;
    if (this.dialog != null && Util.isTextEmpty(this.dialogTitle)) {
      this.dialog.setTitle(this.defaultDialogTitle);
    }
  }

  /**
   * 获取对话框标题：优先使用setDialogTitle设置的值，否则按打开/保存模式使用默认标题
   * 
   * @return 对话框标题
   */
  private String getDialogTitle() {
    return Util.isTextEmpty(this.dialogTitle) ? this.defaultDialogTitle : this.dialogTitle;
  }

  /**
   * 设置当前目录
   * 
   * @param directory 当前目录
   */
  public void setCurrentDirectory(File directory) {
    if (directory != null && directory.isDirectory()) {
      this.currentDirectory = directory;
    }
  }

  /**
   * 获取当前目录
   * 
   * @return 当前目录
   */
  public File getCurrentDirectory() {
    return this.currentDirectory;
  }

  /**
   * 添加一个可供选择的文件过滤器
   * 
   * @param filter 待添加的文件过滤器
   */
  public void addChoosableFileFilter(FileFilter filter) {
    if (filter == null || this.choosableFilters.contains(filter)) {
      return;
    }
    this.choosableFilters.add(filter);
  }

  /**
   * 设置当前使用的文件过滤器
   * 
   * @param filter 当前使用的文件过滤器
   */
  public void setFileFilter(FileFilter filter) {
    this.fileFilter = filter;
    if (this.tableModel != null) {
      this.refreshTable();
    }
  }

  /**
   * 获取当前使用的文件过滤器
   * 
   * @return 当前使用的文件过滤器
   */
  public FileFilter getFileFilter() {
    return this.fileFilter;
  }

  /**
   * 获取所有可供选择的文件过滤器
   * 
   * @return 可供选择的文件过滤器数组
   */
  public FileFilter[] getChoosableFileFilters() {
    return this.choosableFilters.toArray(new FileFilter[this.choosableFilters.size()]);
  }

  /**
   * 获取接受所有文件的过滤器
   * 
   * @return 接受所有文件的过滤器
   */
  public FileFilter getAcceptAllFileFilter() {
    return this.acceptAllFileFilter;
  }

  /**
   * 文件列表（列表显示方式）的数据模型，与表格模型共享同一个文件集合
   * 
   * @author 冰原
   * 
   */
  private static class FileListModel extends AbstractListModel<File> {
    private static final long serialVersionUID = 1L;
    private final List<File> files;

    public FileListModel(List<File> files) {
      this.files = files;
    }

    public int getSize() {
      return this.files.size();
    }

    public File getElementAt(int index) {
      if (index < 0 || index >= this.files.size()) {
        return null;
      }
      return this.files.get(index);
    }

    /**
     * 通知列表内容已全部改变
     */
    public void refresh() {
      this.fireContentsChanged(this, 0, Math.max(this.files.size() - 1, 0));
    }
  }

  /**
   * 文件表格（详细信息显示方式）的数据模型，与列表模型共享同一个文件集合
   * 
   * @author 冰原
   * 
   */
  private static class FileTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;
    private final List<File> files;

    public FileTableModel(List<File> files) {
      this.files = files;
    }

    public int getRowCount() {
      return this.files.size();
    }

    public int getColumnCount() {
      return COLUMN_NAMES.length;
    }

    public String getColumnName(int column) {
      return COLUMN_NAMES[column];
    }

    public Class<?> getColumnClass(int columnIndex) {
      if (columnIndex == 0) {
        return File.class;
      }
      return Long.class;
    }

    public Object getValueAt(int rowIndex, int columnIndex) {
      File file = this.files.get(rowIndex);
      if (columnIndex == 0) {
        return file;
      } else if (columnIndex == 1) {
        return file.isFile() ? Long.valueOf(file.length()) : null;
      } else {
        return Long.valueOf(file.lastModified());
      }
    }

    /**
     * 获取指定行的文件，行号非法时返回null
     * 
     * @param rowIndex 行号
     * @return 对应的文件
     */
    public File getFileAt(int rowIndex) {
      if (rowIndex < 0 || rowIndex >= this.files.size()) {
        return null;
      }
      return this.files.get(rowIndex);
    }
  }

  /**
   * 自绘符号按钮：符号由按钮自身居中绘制，不交给外观的按钮文本布局，
   * 避免Metal/Nimbus等外观把符号截断成"..."
   */
  private static class SymbolButton extends JButton {
    private static final long serialVersionUID = 1L;
    private final String symbol;

    SymbolButton(String symbol) {
      super(""); // 文本置空，避免外观绘制文本导致截断
      this.symbol = symbol;
      setHorizontalAlignment(SwingConstants.CENTER);
      setVerticalAlignment(SwingConstants.CENTER);
    }

    @Override
    protected void paintComponent(java.awt.Graphics g) {
      super.paintComponent(g); // 由外观绘制背景、边框、按下等状态
      drawSymbol(g, this, symbol);
    }
  }

  /**
   * 自绘符号切换按钮（列表/详细信息），用于ButtonGroup的选中状态
   */
  private static class SymbolToggleButton extends JToggleButton {
    private static final long serialVersionUID = 1L;
    private final String symbol;

    SymbolToggleButton(String symbol, boolean selected) {
      super("", selected);
      this.symbol = symbol;
      setHorizontalAlignment(SwingConstants.CENTER);
      setVerticalAlignment(SwingConstants.CENTER);
    }

    @Override
    protected void paintComponent(java.awt.Graphics g) {
      super.paintComponent(g);
      drawSymbol(g, this, symbol);
    }
  }

  /**
   * 在按钮正中绘制符号文本
   */
  private static void drawSymbol(java.awt.Graphics g, AbstractButton button, String symbol) {
    if (symbol == null || symbol.length() == 0) {
      return;
    }
    java.awt.FontMetrics fm = g.getFontMetrics(button.getFont());
    int x = (button.getWidth() - fm.stringWidth(symbol)) / 2;
    int y = (button.getHeight() - fm.getHeight()) / 2 + fm.getAscent();
    g.setColor(button.getForeground());
    g.drawString(symbol, x, y);
  }

  /**
   * "列表"显示方式的渲染器，显示系统图标和文件名
   * 
   * @author 冰原
   * 
   */
  private static class FileListRenderer extends DefaultListCellRenderer {
    private static final long serialVersionUID = 1L;

    public Component getListCellRendererComponent(JList<?> list, Object value,
        int index, boolean isSelected, boolean cellHasFocus) {
      super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
      this.setIconTextGap(6);
      this.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
      if (value instanceof File) {
        File file = (File) value;
        this.setIcon(scaleIcon(FileSystemView.getFileSystemView().getSystemIcon(file)));
        this.setText(getDisplayName(file));
      }
      return this;
    }
  }

  /**
   * "名称"列的渲染器，显示系统图标和文件名
   * 
   * @author 冰原
   * 
   */
  private static class FileNameRenderer extends DefaultTableCellRenderer {
    private static final long serialVersionUID = 1L;

    public Component getTableCellRendererComponent(JTable table, Object value,
        boolean isSelected, boolean hasFocus, int row, int column) {
      super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
      if (value instanceof File) {
        File file = (File) value;
        this.setIcon(scaleIcon(FileSystemView.getFileSystemView().getSystemIcon(file)));
        this.setText(getDisplayName(file));
      }
      return this;
    }
  }

  /**
   * "大小"列的渲染器，将字节数格式化为易读的文字，目录不显示大小
   * 
   * @author 冰原
   * 
   */
  private static class SizeRenderer extends DefaultTableCellRenderer {
    private static final long serialVersionUID = 1L;

    public Component getTableCellRendererComponent(JTable table, Object value,
        boolean isSelected, boolean hasFocus, int row, int column) {
      super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
      if (value instanceof Long) {
        this.setText(Util.formatFileSize(((Long) value).longValue()));
      } else {
        this.setText("");
      }
      this.setHorizontalAlignment(SwingConstants.RIGHT);
      return this;
    }
  }

  /**
   * "修改时间"列的渲染器
   * 
   * @author 冰原
   * 
   */
  private static class DateRenderer extends DefaultTableCellRenderer {
    private static final long serialVersionUID = 1L;

    public Component getTableCellRendererComponent(JTable table, Object value,
        boolean isSelected, boolean hasFocus, int row, int column) {
      super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
      this.setText(value instanceof Long
          ? DATE_FORMAT.format(new java.util.Date(((Long) value).longValue())) : "");
      return this;
    }
  }

  /**
   * 接受所有文件的过滤器
   * 
   * @author 冰原
   * 
   */
  private static class AcceptAllFileFilter extends FileFilter {
    public boolean accept(File file) {
      return true;
    }

    public String getDescription() {
      return "所有文件(*.*)";
    }
  }

  /**
   * 忽略大小写地比较两个名称：先按小写比较，完全相同时再按自然顺序区分，
   * 这样"Apple.txt"与"banana.txt"会按a、b排序，不会被大写字母的编码值打乱
   * 
   * @param name1 待比较的名称
   * @param name2 待比较的名称
   * @return 比较结果
   */
  private static int compareNamesIgnoreCase(String name1, String name2) {
    String lower1 = name1.toLowerCase(Locale.ROOT);
    String lower2 = name2.toLowerCase(Locale.ROOT);
    int result = lower1.compareTo(lower2);
    return result != 0 ? result : name1.compareTo(name2);
  }

  /**
   * 比较两个long值
   * 
   * @param value1 待比较的值
   * @param value2 待比较的值
   * @return 比较结果
   */
  private static int compareLong(long value1, long value2) {
    return value1 < value2 ? -1 : (value1 > value2 ? 1 : 0);
  }

  /**
   * 获取文件的显示名称。根目录（如"/"、Windows下的"C:\"）getName为空，需显示完整路径
   * 
   * @param file 文件
   * @return 用于显示的名称
   */
  private static String getDisplayName(File file) {
    String name = file.getName();
    return Util.isTextEmpty(name) ? file.getPath() : name;
  }

  /**
   * 将系统图标缩放到列表项使用的统一大小
   * 
   * @param icon 原始图标
   * @return 缩放后的图标
   */
  private static javax.swing.Icon scaleIcon(javax.swing.Icon icon) {
    if (!(icon instanceof javax.swing.ImageIcon)) { // 非图片图标直接使用
      return icon;
    }
    if (icon.getIconWidth() <= ICON_SIZE && icon.getIconHeight() <= ICON_SIZE) {
      return icon;
    }
    java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
        ICON_SIZE, ICON_SIZE, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    java.awt.Graphics2D graphics = image.createGraphics();
    graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
        java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    graphics.drawImage(((javax.swing.ImageIcon) icon).getImage(), 0, 0, ICON_SIZE, ICON_SIZE,
        null);
    graphics.dispose();
    return new javax.swing.ImageIcon(image);
  }

  /**
   * 获取路径下拉列表各行使用的目录图标
   * 
   * @param value 行对应的对象，File为具体目录，其他（"计算机"）使用通用文件夹图标
   * @return 目录图标
   */
  private static javax.swing.Icon getDirectoryIcon(Object value) {
    if (value instanceof File) {
      return scaleIcon(FileSystemView.getFileSystemView().getSystemIcon((File) value));
    }
    javax.swing.Icon icon = UIManager.getIcon("FileView.directoryIcon");
    if (icon == null) { // 某些外观下没有该图标，回退到主目录的文件夹图标
      icon = FileSystemView.getFileSystemView()
          .getSystemIcon(new File(System.getProperty("user.home")));
    }
    return scaleIcon(icon);
  }

}
