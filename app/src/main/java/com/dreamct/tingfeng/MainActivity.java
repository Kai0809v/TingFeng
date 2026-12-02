package com.dreamct.tingfeng;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.dreamct.tingfeng.ui.home.HomeFragment;
import com.dreamct.tingfeng.ui.navigation.AppShellInstaller;
import com.dreamct.tingfeng.ui.navigation.MainPagerAdapter;
import com.dreamct.tingfeng.ui.navigation.TopBarAnimatable;
import com.dreamct.tingfeng.utilities.AppWallpaperApplier;

/**
 * 应用宿主：整页由单一 Compose 外壳（[AppShellInstaller]）承载，
 * 内部通过 AndroidView 托管 ViewPager2，Dock 与 pager 同属一棵 Compose 树。
 *
 * 液态玻璃与风笺走同一条外壳路径：仅玻璃风格 + API 31+ 时外壳启用
 * layerBackdrop 采样与背景 Canvas，低版本不再维护第二条 View 外壳。
 */
public class MainActivity extends AppCompatActivity {

    private ViewPager2 mainPager;

    // 顶栏入场动画：记录上次页位置（初始 = 冷启动主页），onPageSelected 时
    // 与目标页不同才算真正切页（setCurrentItem 在 callback 注册之前执行，
    // 冷启动回调不会到达本 callback；部分设备还会补发初始位置的回调，
    // 因此不能用「首次回调跳过」标志，必须按位置变化判断）
    private int lastSelectedTopBarPage = MainPagerAdapter.POSITION_HOME;

    // 切页后新页视图尚未创建（懒加载首切）时挂起的待播动画页位置（-1 = 无）
    private int pendingTopBarEntrance = -1;

    /** onSaveInstanceState 保存的最后停留页 key（recreate/旋转后恢复用） */
    private static final String KEY_LAST_PAGE = "last_selected_page";

    /** 供主页顶栏「未运行 · 去开启」等入口直接切到设置页 */
    public void openSettingsTab() {
        if (mainPager != null) {
            mainPager.setCurrentItem(MainPagerAdapter.POSITION_SETTINGS, true);
        }
    }

    /**
     * 刷新主页通知卡片样式（设置页样式变化后调用）：
     * ViewPager2 常驻架构下主页视图不随切页销毁重建，必须主动重应用样式。
     */
    public void refreshHomeCards() {
        for (Fragment f : getSupportFragmentManager().getFragments()) {
            if (f instanceof HomeFragment && f.getView() != null) {
                ((HomeFragment) f).refreshCardStyles();
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // 应用主题（全局配色）：必须先于 super.onCreate / setContentView 叠加
        // 主题覆盖样式（TingTheme.applyTo 注释说明覆盖范围与切换机制）
        com.dreamct.tingfeng.ui.theme.TingTheme.applyTo(this);
        super.onCreate(savedInstanceState);
        // 沉浸式：状态栏/导航栏透明，壁纸与应用背景直接延伸到系统栏后面。
        // 状态栏图标外观不在此定死：各 Fragment 按顶栏实际背景色自适应
        // （utilities.SystemBars.applyStatusBarIconAppearance），暗色主题下
        // 顶栏为深色 colorSurface → 浅色图标，避免黑底黑图标不可见。
        EdgeToEdge.enable(this, SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT));
        // 系统栏完全交给应用自绘：状态栏/导航栏透明，并关闭系统在透明系统栏后追加的
        // 对比度遮罩（否则手势条区域的壁纸会被一层灰白遮罩盖住，状态栏也会出现色带）。
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        // 三个 tab 页常驻 ViewPager2（懒加载：启动仅创建主页，其余页首次切换才建，
        // 之后切换零重建）。禁用滑动手势：页面切换只由底部 Dock 驱动。
        mainPager = new ViewPager2(this);
        mainPager.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        mainPager.setAdapter(new MainPagerAdapter(this));
        mainPager.setUserInputEnabled(false);
        // 起点页：冷启动 = 主页 tab；recreate（切主题）/旋转 = 恢复最后停留页。
        // 必须在 onCreate 内按保存状态显式恢复——ViewPager2 自身的状态恢复
        // 会拉回恢复前页面且不触发 onPageSelected；这里 setCurrentItem 立即生效
        // 且早于外壳组合，Dock 主动同步后选中态与页面一致。
        if (savedInstanceState == null) {
            mainPager.setCurrentItem(MainPagerAdapter.POSITION_HOME, false);
        } else {
            int savedPage = savedInstanceState.getInt(
                    KEY_LAST_PAGE, MainPagerAdapter.POSITION_HOME);
            mainPager.setCurrentItem(savedPage, false);
            lastSelectedTopBarPage = savedPage;
        }

        // Fragment 内容避开系统栏：顶部留出状态栏高度（状态栏区域透出壁纸，
        // 与应用界面融合），底部留出导航栏高度；浮动 Dock 自己处理系统栏内边距。
        ViewCompat.setOnApplyWindowInsetsListener(mainPager, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 关闭 pager 内部 RecyclerView 的裁剪：主页顶栏负 margin 越界延伸进
        // 状态栏区域。页面 onAttach 会沿父链关闭裁剪，这里在布局后补齐兜底，
        // 保证首次进入时越界绘制不被裁。
        mainPager.addOnLayoutChangeListener((v, left, top, right, bottom,
                                             oldLeft, oldTop, oldRight, oldBottom) ->
                ensurePagerUnclipped());

        // 应用外壳：ComposeView 为整个窗口内容，pager 在其中以 AndroidView 托管，
        // Dock 与背景采样同属这一棵 Compose 树（双风格统一路径）。
        ComposeView shell = new ComposeView(this);
        AppShellInstaller.install(shell, mainPager);
        setContentView(shell);

        // 主题切换揭示动画：设置页切主题 recreate 后，新首帧以点击点为圆心
        // 圆形展开新主题内容（无 pending 标志则立即返回，无副作用）
        com.dreamct.tingfeng.ui.animation.ThemeRevealAnimator.playIfPending(this);

        // 应用内图片优先；未启用时恢复透出的系统壁纸与其透明度遮罩。
        // 必须在 setContentView 之后：宿主 = 外壳 ComposeView。
        AppWallpaperApplier.applyConfigured(this);

        shell.post(this::ensurePagerUnclipped);

        // 切页顶栏过渡：新页顶栏从屏幕外滑入（页面实现 TopBarAnimatable，
        // translationY 位移不透壁纸）。视图已建则立即播，未建（懒加载首切）
        // 则挂起待 Fragment 视图创建后经 consumePendingTopBarEntrance 领取。
        mainPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                // 与上次页相同 = 冷启动初始/补发回调，不算切页，不播动画
                if (position == lastSelectedTopBarPage) return;
                lastSelectedTopBarPage = position;
                pendingTopBarEntrance = position;
                // FragmentStateAdapter 的 fragment tag 约定为 "f" + itemId（默认 = position）
                Fragment f = getSupportFragmentManager().findFragmentByTag("f" + position);
                if (f instanceof TopBarAnimatable && f.getView() != null) {
                    ((TopBarAnimatable) f).playTopBarEntrance();
                    pendingTopBarEntrance = -1;
                }
            }
        });

        // 返回键：非主页 tab 先回主页 tab，再按系统默认退出
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (mainPager.getCurrentItem() != MainPagerAdapter.POSITION_HOME) {
                    mainPager.setCurrentItem(MainPagerAdapter.POSITION_HOME, false);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });
    }

    /** 关闭 pager 内部 RecyclerView 的裁剪，允许顶栏越界绘制进状态栏区域。 */
    private void ensurePagerUnclipped() {
        if (mainPager == null) return;
        View inner = mainPager.getChildAt(0);
        if (inner instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) inner;
            group.setClipChildren(false);
            group.setClipToPadding(false);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        // 记录最后停留页：recreate（切主题）/旋转后 onCreate 按此恢复起点页。
        // ViewPager2 自身的状态恢复不触发 onPageSelected（Dock 无法被动对齐），
        // 必须自己保存并在 onCreate 显式 setCurrentItem（见 onCreate 注释）
        if (mainPager != null) {
            outState.putInt(KEY_LAST_PAGE, mainPager.getCurrentItem());
        }
        super.onSaveInstanceState(outState);
    }

    /**
     * Fragment 视图创建晚于切页回调时，领取待播的顶栏入场动画（取走即清）。
     * 懒加载下切页只创建目标页，第一个来领取的即目标页。
     */
    public boolean consumePendingTopBarEntrance() {
        if (pendingTopBarEntrance >= 0) {
            pendingTopBarEntrance = -1;
            return true;
        }
        return false;
    }

    @Override
    protected void onStart() {
        super.onStart();
        // 后台期间系统壁纸可能被更换：回前台重应用背景（壁纸 bitmap 按系统
        // 壁纸 id 缓存，未更换时零开销命中；应用内壁纸同样有 asset 缓存）
        AppWallpaperApplier.applyConfigured(this);
    }
}
