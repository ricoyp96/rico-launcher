package io.github.ricoyp96.ricolauncher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.Build;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.app.LocaleManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.DialogInterface;
import android.graphics.drawable.GradientDrawable;
import android.widget.ArrayAdapter;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.provider.Settings;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        String lang = null;
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleManager lm = base.getSystemService(LocaleManager.class);
            if (lm != null && !lm.getApplicationLocales().isEmpty()) {
                lang = lm.getApplicationLocales().get(0).getLanguage();
            }
        }
        if (lang == null) {
            lang = Resources.getSystem().getConfiguration().locale.getLanguage();
        }
        Locale locale = new Locale("id".equals(lang) ? "in" : lang);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    private LinearLayout pager;
    private GridLayout drawerList;
    private EditText homeSearch;
    private EditText drawerSearch;
    private boolean keyboardWasOpen;
    private boolean imeWasOpen;
    private boolean transferringSearch;
    private boolean keyboardWatcherSet;
    private List<AppEntry> allApps = new ArrayList<AppEntry>();
    private final HashMap<String, Bitmap> circularIconCache =
        new HashMap<String, Bitmap>();
    private long lastBackPressTime = 0L;
    private static final int PAGE_WIDGET = 0;
    private static final int PAGE_HOME = 1;
    private static final int PAGE_DRAWER = 2;
    private int currentPage = PAGE_HOME;
    private static final int REQUEST_BIND_WIDGET = 1001;
    private static final int REQUEST_CONFIGURE_WIDGET = 1002;
    private AppWidgetManager widgetManager;
    private AppWidgetHost widgetHost;
    private GridLayout widgetGrid;
    private int pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private AppWidgetProviderInfo pendingWidgetInfo;
    private final java.util.List<int[]> widgetEntries =
            new ArrayList<int[]>();
    private boolean suppressSearchWatcher = false;

    private int screenWidth;
    private float touchStartX;
    private float touchStartY;
    private float startTranslationX;
    private boolean dragging = false;
    private ValueAnimator snapAnimator;

private Bitmap getCircularIcon(AppEntry app) {
    Bitmap cached = circularIconCache.get(app.packageName);
    if (cached != null) {
        return cached;
    }
    Bitmap created = makeCircularIcon(app.icon, dp(56));
    circularIconCache.put(app.packageName, created);
    return created;
}

private Bitmap makeCircularIcon(Drawable icon, int size) {
    Bitmap bmp = Bitmap.createBitmap(size, size,
            Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bmp);

    Path clip = new Path();
    clip.addCircle(size / 2f, size / 2f, size / 2f,
            Path.Direction.CW);
    canvas.clipPath(clip);

    if (Build.VERSION.SDK_INT >= 26
            && icon instanceof AdaptiveIconDrawable) {
        AdaptiveIconDrawable adaptive =
                (AdaptiveIconDrawable) icon;
        int inset = -size / 6;
        Drawable bg = adaptive.getBackground();
        Drawable fg = adaptive.getForeground();
        if (bg != null) {
            bg.setBounds(inset, inset, size - inset, size - inset);
            bg.draw(canvas);
        }
        if (fg != null) {
            fg.setBounds(inset, inset, size - inset, size - inset);
            fg.draw(canvas);
        }
    } else {
        canvas.drawColor(Color.WHITE);
        int pad = size / 8;
        icon.setBounds(pad, pad, size - pad, size - pad);
        icon.draw(canvas);
    }
    return bmp;
}

    private static class AppEntry {
        String packageName;
        String label;
        Drawable icon;
        Intent launchIntent;

        AppEntry(String packageName, String label, Drawable icon,
                 Intent launchIntent) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
            this.launchIntent = launchIntent;
        }
    }

    private static class HomeEntry {
        String label;
        AppEntry app;

        HomeEntry(String label, AppEntry app) {
            this.label = label;
            this.app = app;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        screenWidth = getResources().getDisplayMetrics().widthPixels;
        allApps = getAllLauncherApps();

        pager = new LinearLayout(this);
        pager.setOrientation(LinearLayout.HORIZONTAL);

        pager.addView(createWidgetPage(), new LinearLayout.LayoutParams(
                screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        pager.addView(createHomePage(), new LinearLayout.LayoutParams(
                screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        pager.addView(createDrawerPage(), new LinearLayout.LayoutParams(
                screenWidth, ViewGroup.LayoutParams.MATCH_PARENT));
        pager.setTranslationX(-screenWidth);

        FrameLayout root = new FrameLayout(this);
        root.addView(pager, new FrameLayout.LayoutParams(
                screenWidth * 3, ViewGroup.LayoutParams.MATCH_PARENT));

        liftSearch(homeSearch, root);
        liftSearch(drawerSearch, root);
        updateSearchVisibility();

        refreshDrawer("");
        widgetManager = AppWidgetManager.getInstance(this);
        widgetHost = new AppWidgetHost(this, 1024);
        setContentView(root);
        loadWidgetEntries();
        renderWidgets();
        handleAssistIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);

        if (intent.getBooleanExtra("open_search", false)
                || Intent.ACTION_ASSIST.equals(intent.getAction())) {
            handleAssistIntent(intent);
            return;
        }

        if (currentPage != PAGE_HOME) {
            goToPage(PAGE_HOME, true);
        }
    }

    private void handleAssistIntent(Intent intent) {
        if (intent == null
                || (!intent.getBooleanExtra("open_search", false)
                && !Intent.ACTION_ASSIST.equals(intent.getAction()))) {
            return;
        }
        intent.removeExtra("open_search");
        openDrawerWithQuery("", true);
    }

    // ---------- Sentuhan: halaman ngikutin jari ----------

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                touchStartX = event.getX();
                touchStartY = event.getY();
                startTranslationX = pager.getTranslationX();
                dragging = false;
                if (snapAnimator != null) {
                    snapAnimator.cancel();
                }
                break;

            case MotionEvent.ACTION_MOVE:
                float deltaX = event.getX() - touchStartX;
                float deltaY = event.getY() - touchStartY;

                if (!dragging
                        && Math.abs(deltaX) > dp(12)
                        && Math.abs(deltaX) > Math.abs(deltaY)) {
                    dragging = true;
                    // Batalkan klik/scroll yang sedang jalan di anak view
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                }

                if (dragging) {
                    float target = startTranslationX + deltaX;
                    if (target > 0) {
                        target = 0;
                    }
                    if (target < -screenWidth * 2) {
                        target = -screenWidth * 2;
                    }
                    pager.setTranslationX(target);
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    float totalDeltaX = event.getX() - touchStartX;

                    int targetPage;
                    if (totalDeltaX < -dp(60)) {
                        targetPage = Math.min(PAGE_DRAWER, currentPage + 1);
                    } else if (totalDeltaX > dp(60)) {
                        targetPage = Math.max(PAGE_WIDGET, currentPage - 1);
                    } else {
                        targetPage = Math.round(
                                -pager.getTranslationX() / screenWidth);
                    }

                    goToPage(targetPage, true);
                    return true;
                }
                break;
        }

        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        allApps = getAllLauncherApps();
        refreshDrawer(drawerSearch == null
                ? "" : drawerSearch.getText().toString());
    }

    private void liftSearch(final EditText search, final FrameLayout root) {
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        if (search == null) {
            return;
        }
        ViewGroup parent = (ViewGroup) search.getParent();
        if (parent != null) {
            int index = parent.indexOfChild(search);
            parent.removeView(search);
            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(80)));
            parent.addView(spacer, index);
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(18);
        params.rightMargin = dp(18);
        params.topMargin = dp(44);
        root.addView(search, params);
        if (!keyboardWatcherSet) {
            keyboardWatcherSet = true;
            root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                android.graphics.Rect r = new android.graphics.Rect();
                root.getWindowVisibleDisplayFrame(r);
                int screenH = root.getResources().getDisplayMetrics().heightPixels;
                boolean open = screenH - r.bottom > screenH * 0.15;
                if (keyboardWasOpen && !open) {
                    if (homeSearch != null) homeSearch.setCursorVisible(false);
                    if (drawerSearch != null) drawerSearch.setCursorVisible(false);
                    EditText focused = null;
                    if (homeSearch != null && homeSearch.hasFocus()) {
                        focused = homeSearch;
                    } else if (drawerSearch != null && drawerSearch.hasFocus()) {
                        focused = drawerSearch;
                    }
                    if (focused != null) {
                        android.view.View parent = (android.view.View) focused.getParent();
                        focused.clearFocus();
                        if (parent != null) {
                            parent.requestFocus();
                        }
                    }
                }
                keyboardWasOpen = open;
                }
            });
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                getWindow().getDecorView().setOnApplyWindowInsetsListener(new android.view.View.OnApplyWindowInsetsListener() {
                    @Override
                    public android.view.WindowInsets onApplyWindowInsets(
                            android.view.View v, android.view.WindowInsets insets) {
                        boolean open = insets.isVisible(
                                android.view.WindowInsets.Type.ime());
                        if (imeWasOpen && !open) {
                            if (homeSearch != null) {
                                homeSearch.setCursorVisible(false);
                                homeSearch.clearFocus();
                            }
                            if (drawerSearch != null) {
                                drawerSearch.setCursorVisible(false);
                                drawerSearch.clearFocus();
                            }
                            root.requestFocus();
                        }
                        imeWasOpen = open;
                        return insets;
                    }
                });
            }
        }
    }

    private void updateSearchVisibility() {
        if (homeSearch != null) {
            homeSearch.setVisibility(currentPage == PAGE_DRAWER ? View.GONE : View.VISIBLE);
        }
        if (drawerSearch != null) {
            drawerSearch.setVisibility(currentPage == PAGE_DRAWER ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void onBackPressed() {
        if (currentPage != PAGE_HOME) {
            goToPage(PAGE_HOME, true);
        }
        // Di beranda: diam saja, launcher tidak boleh keluar
    }

    private void goToPage(final int page, boolean animate) {
        if (homeSearch != null) homeSearch.setCursorVisible(false);
        if (drawerSearch != null) drawerSearch.setCursorVisible(false);
        if (!transferringSearch) hideKeyboard();
        currentPage = page;
        updateSearchVisibility();
        float targetX = -page * screenWidth;

        if (!animate) {
            pager.setTranslationX(targetX);
            if (page != PAGE_DRAWER) {
                clearSearches();
                hideKeyboard();
            }
            return;
        }

        if (snapAnimator != null) {
            snapAnimator.cancel();
        }

        snapAnimator = ValueAnimator.ofFloat(pager.getTranslationX(), targetX);
        snapAnimator.setDuration(260);
        snapAnimator.setInterpolator(new DecelerateInterpolator());
        snapAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                pager.setTranslationX((Float) animation.getAnimatedValue());
            }
        });
        snapAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                // Bersih-bersih setelah animasi selesai, bukan sebelumnya
                if (page != PAGE_DRAWER) {
                    clearSearches();
                    hideKeyboard();
                    if (homeSearch != null) {
                        homeSearch.setCursorVisible(false);
                        homeSearch.clearFocus();
                    }
                    if (drawerSearch != null) {
                        drawerSearch.setCursorVisible(false);
                        drawerSearch.clearFocus();
                    }
                }
            }
        });
        snapAnimator.start();
    }

    private void clearSearches() {
        String homeText = homeSearch == null ? "" : homeSearch.getText().toString();
        String drawerText = drawerSearch == null ? "" : drawerSearch.getText().toString();

        if (homeText.length() == 0 && drawerText.length() == 0) {
            return;
        }

        suppressSearchWatcher = true;
        if (homeSearch != null) {
            homeSearch.setText("");
        }
        if (drawerSearch != null) {
            drawerSearch.setText("");
        }
        suppressSearchWatcher = false;

        if (drawerText.length() > 0) {
            refreshDrawer("");
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (widgetHost != null) {
            widgetHost.startListening();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (widgetHost != null) {
            widgetHost.stopListening();
        }
    }

    private int widgetColumns(AppWidgetProviderInfo info) {
        int columns;
        if (android.os.Build.VERSION.SDK_INT >= 31
                && info.targetCellWidth > 0) {
            columns = info.targetCellWidth;
        } else {
            columns = (info.minWidth + 30) / 70;
        }
        return Math.max(1, Math.min(4, columns));
    }

    private int widgetRows(AppWidgetProviderInfo info) {
        int rows;
        if (android.os.Build.VERSION.SDK_INT >= 31
                && info.targetCellHeight > 0) {
            rows = info.targetCellHeight;
        } else {
            rows = ((info.minHeight > 0
                    ? info.minHeight : info.minHeight) + 30) / 70;
        }
        return Math.max(1, Math.min(6, rows));
    }

    private void showWidgetPicker() {
        final java.util.List<AppWidgetProviderInfo> providers =
                widgetManager.getInstalledProviders();
        Collections.sort(providers,
                new Comparator<AppWidgetProviderInfo>() {
                    @Override
                    public int compare(AppWidgetProviderInfo a,
                                       AppWidgetProviderInfo b) {
                        return a.loadLabel(getPackageManager())
                                .compareToIgnoreCase(
                                        b.loadLabel(getPackageManager()));
                    }
                });

        String[] labels = new String[providers.size()];
        for (int i = 0; i < providers.size(); i++) {
            AppWidgetProviderInfo info = providers.get(i);
            labels[i] = info.loadLabel(getPackageManager())
                    + "  (" + widgetColumns(info)
                    + "x" + widgetRows(info) + ")";
        }

        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(R.string.add_widget)
                .setAdapter(new ArrayAdapter<String>(this,
                                android.R.layout.simple_list_item_1, labels) {
                            @Override
                            public View getView(int position, View convertView,
                                                ViewGroup parent) {
                                TextView item = (TextView) super.getView(
                                        position, convertView, parent);
                                item.setTextColor(getColor(R.color.text_primary));
                                item.setShadowLayer(0, 0, 0, 0);
                                return item;
                            }
                        },
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog,
                                                int which) {
                                startAddingWidget(providers.get(which));
                            }
                        })
                .show();
    }

    private void startAddingWidget(AppWidgetProviderInfo info) {
        pendingWidgetInfo = info;
        pendingWidgetId = widgetHost.allocateAppWidgetId();
        if (widgetManager.bindAppWidgetIdIfAllowed(
                pendingWidgetId, info.provider)) {
            configureOrFinishWidget();
        } else {
            Intent intent = new Intent(
                    AppWidgetManager.ACTION_APPWIDGET_BIND);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    pendingWidgetId);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
                    info.provider);
            startActivityForResult(intent, REQUEST_BIND_WIDGET);
        }
    }

    private void configureOrFinishWidget() {
        if (pendingWidgetInfo.configure != null) {
            try {
                widgetHost.startAppWidgetConfigureActivityForResult(
                        this, pendingWidgetId, 0,
                        REQUEST_CONFIGURE_WIDGET, null);
                return;
            } catch (Exception exception) {
            }
        }
        finishAddingWidget();
    }

    private void cancelPendingWidget() {
        if (pendingWidgetId
                != AppWidgetManager.INVALID_APPWIDGET_ID) {
            widgetHost.deleteAppWidgetId(pendingWidgetId);
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        pendingWidgetInfo = null;
    }

    private void finishAddingWidget() {
        int[] entry = new int[]{pendingWidgetId,
                widgetColumns(pendingWidgetInfo),
                widgetRows(pendingWidgetInfo)};
        widgetEntries.add(entry);
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        pendingWidgetInfo = null;
        saveWidgetEntries();
        renderWidgets();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_BIND_WIDGET) {
            if (resultCode == RESULT_OK) {
                configureOrFinishWidget();
            } else {
                cancelPendingWidget();
            }
        } else if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            if (resultCode == RESULT_OK) {
                finishAddingWidget();
            } else {
                cancelPendingWidget();
            }
        }
    }

    private void loadWidgetEntries() {
        widgetEntries.clear();
        String saved = getSharedPreferences("widgets", MODE_PRIVATE)
                .getString("entries", "");
        if (saved.length() == 0) {
            return;
        }
        for (String part : saved.split(";")) {
            String[] fields = part.split(",");
            if (fields.length == 3) {
                widgetEntries.add(new int[]{
                        Integer.parseInt(fields[0]),
                        Integer.parseInt(fields[1]),
                        Integer.parseInt(fields[2])});
            }
        }
    }

    private void saveWidgetEntries() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < widgetEntries.size(); i++) {
            int[] entry = widgetEntries.get(i);
            AppWidgetProviderInfo spanInfo =
                    widgetManager.getAppWidgetInfo(entry[0]);
            if (spanInfo != null && (entry[1] <= 0 || entry[2] <= 0)) {
                entry[1] = Math.max(1, Math.min(4,
                        (spanInfo.minWidth + 30) / 70));
                entry[2] = Math.max(1,
                        ((spanInfo.minHeight > 0
                                ? spanInfo.minHeight
                                : spanInfo.minHeight) + 30) / 70);
            }
            if (i > 0) {
                builder.append(';');
            }
            builder.append(entry[0]).append(',')
                    .append(entry[1]).append(',')
                    .append(entry[2]);
        }
        getSharedPreferences("widgets", MODE_PRIVATE).edit()
                .putString("entries", builder.toString()).apply();
    }

    private void renderWidgets() {
        if (widgetGrid == null || widgetHost == null) {
            return;
        }
        boolean pruned = false;
        for (int i = widgetEntries.size() - 1; i >= 0; i--) {
            if (widgetManager.getAppWidgetInfo(
                    widgetEntries.get(i)[0]) == null) {
                widgetEntries.remove(i);
                pruned = true;
            }
        }
        if (pruned) {
            saveWidgetEntries();
        }
        widgetGrid.removeAllViews();
        if (widgetEntries.isEmpty()) {
            TextView emptyHint = createText(
                    getString(R.string.widget_empty_hint), 16, false);
            emptyHint.setGravity(Gravity.CENTER);
            emptyHint.setAlpha(0.6f);
            GridLayout.LayoutParams hintParams = new GridLayout.LayoutParams(
                    GridLayout.spec(1), GridLayout.spec(0, 4));
            hintParams.width = getResources().getDisplayMetrics().widthPixels - dp(32);
            hintParams.height = dp(420);
            widgetGrid.addView(emptyHint, hintParams);
        }
        int cell = (screenWidth - dp(36)) / 4;
        boolean[][] occupied = new boolean[64][4];

        for (int i = 0; i < widgetEntries.size(); i++) {
            final int index = i;
            int[] entry = widgetEntries.get(i);
            AppWidgetProviderInfo info =
                    widgetManager.getAppWidgetInfo(entry[0]);
            if (info == null) {
                continue;
            }


            AppWidgetHostView hostView = widgetHost.createView(
                    this, entry[0], info);
            hostView.setAppWidget(entry[0], info);
            float density = getResources().getDisplayMetrics().density;
            int wDp = (int) ((cell * entry[1] - dp(8)) / density);
            int hDp = (int) ((dp(70) * entry[2] - dp(8)) / density);
            android.os.Bundle opts = new android.os.Bundle();
            opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp);
            opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp);
            opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp);
            opts.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp);
            hostView.updateAppWidgetOptions(opts);

            int placeRow = 0;
            int placeCol = 0;
            boolean found = false;
            for (int r = 0; r < 64 && !found; r++) {
                for (int c = 0; c + entry[1] <= 4 && !found; c++) {
                    boolean free = true;
                    for (int dr = 0; dr < entry[2] && free; dr++) {
                        for (int dc = 0; dc < entry[1]; dc++) {
                            if (occupied[r + dr][c + dc]) {
                                free = false;
                                break;
                            }
                        }
                    }
                    if (free) {
                        placeRow = r;
                        placeCol = c;
                        found = true;
                    }
                }
            }
            for (int dr = 0; dr < entry[2]; dr++) {
                for (int dc = 0; dc < entry[1]; dc++) {
                    occupied[placeRow + dr][placeCol + dc] = true;
                }
            }
            GridLayout.LayoutParams params =
                    new GridLayout.LayoutParams();
            params.width = cell * entry[1] - dp(8);
            params.height = dp(70) * entry[2] - dp(8);
            params.setMargins(dp(4), dp(4), dp(4), dp(4));
            params.setGravity(Gravity.FILL);
            params.columnSpec = GridLayout.spec(placeCol, entry[1]);
            params.rowSpec = GridLayout.spec(placeRow, entry[2]);
            View wrapper = wrapWidget(hostView, index);
            wrapper.setLayoutParams(params);
            widgetGrid.addView(wrapper);
        }

        TextView addTile = createText("+", 28, false);
        addTile.setGravity(Gravity.CENTER);
        addTile.setTextColor(0x66FFFFFF);
        android.graphics.drawable.GradientDrawable tileBg =
                new android.graphics.drawable.GradientDrawable();
        tileBg.setColor(0x00000000);
        tileBg.setCornerRadius(dp(16));
        tileBg.setStroke(dp(1), 0x33FFFFFF, dp(4), dp(4));
        addTile.setBackground(tileBg);
        GridLayout.LayoutParams tileParams =
                new GridLayout.LayoutParams();
        tileParams.width = cell - dp(8);
        tileParams.height = dp(70) - dp(8);
        tileParams.setMargins(dp(4), dp(4), dp(4), dp(4));
        tileParams.setGravity(Gravity.FILL);
        int tileRow = 0;
        int tileCol = 0;
        boolean tileFound = false;
        for (int r = 0; r < 64 && !tileFound; r++) {
            for (int c = 0; c < 4 && !tileFound; c++) {
                if (!occupied[r][c]) {
                    tileRow = r;
                    tileCol = c;
                    tileFound = true;
                }
            }
        }
        tileParams.columnSpec = GridLayout.spec(tileCol, 1);
        tileParams.rowSpec = GridLayout.spec(tileRow, 1);
        addTile.setLayoutParams(tileParams);
        addTile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showWidgetPicker();
            }
        });
        widgetGrid.addView(addTile);
    }
    private View wrapWidget(View hostView, final int index) {
        FrameLayout wrapper = new FrameLayout(this) {
            private float downX;
            private float downY;
            private boolean longPressed;
            private final Runnable longPress = new Runnable() {
                @Override
                public void run() {
                    longPressed = true;
                        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                        animate().scaleX(0.97f).scaleY(0.97f).setDuration(120).start();
                }
            };

            @Override
            public boolean dispatchTouchEvent(
                    android.view.MotionEvent event) {
                switch (event.getAction()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        longPressed = false;
                        postDelayed(longPress, 550);
                        getParent().requestDisallowInterceptTouchEvent(true);
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        if (longPressed
                                && Math.abs(event.getRawX() - downX) < dp(64)
                                && Math.abs(event.getRawY() - downY) < dp(64)) {
                            break;
                        }
                        if (Math.abs(event.getRawX() - downX) > dp(24)
                                || Math.abs(event.getRawY() - downY)
                                        > dp(24)) {
                            removeCallbacks(longPress);
                            longPressed = false;
                            getParent().requestDisallowInterceptTouchEvent(false);
                        }
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    removeCallbacks(longPress);
                    if (longPressed) {
                        longPressed = false;
                        animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        showWidgetMenu(index);
                        return true;
                    }
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                        removeCallbacks(longPress);
                        if (longPressed) {
                            longPressed = false;
                            animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                            showWidgetMenu(index);
                        }
                        break;
                }
                return super.dispatchTouchEvent(event);
            }
        };
        wrapper.addView(hostView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        wrapper.setClickable(true);
        return wrapper;
    }


    private void showWidgetMenu(final int index) {
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setItems(new String[]{getString(R.string.widget_resize), getString(R.string.widget_remove)},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                if (which == 0) showWidgetResize(index);
                                else confirmRemoveWidget(index);
                            }
                        })
                .show();
    }

    private void showWidgetResize(final int index) {
        final String[] labels = new String[24];
        int n = 0;
        for (int h = 1; h <= 6; h++)
            for (int w = 1; w <= 4; w++)
                labels[n++] = w + " x " + h;
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(R.string.widget_size_title)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int[] entry = widgetEntries.get(index);
                        entry[1] = (which % 4) + 1;
                        entry[2] = (which / 4) + 1;
                        saveWidgetEntries();
                        renderWidgets();
                    }
                })
                .show();
    }

    private void confirmRemoveWidget(final int index) {
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(R.string.remove_widget)
                .setPositiveButton(R.string.remove,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog,
                                                int which) {
                                int[] entry = widgetEntries.get(index);
                                widgetHost.deleteAppWidgetId(entry[0]);
                                widgetEntries.set(index,
                                        new int[]{0, entry[1], entry[2]});
                                saveWidgetEntries();
                                renderWidgets();
                            }
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
    // ---------- Widget page (test stage) ----------

    private View createWidgetPage() {
        LinearLayout page = createPage();

        View searchSpacer = new View(this);
        page.addView(searchSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(80)));

        ScrollView scrollView = new ScrollView(this);
        page.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        widgetGrid = new GridLayout(this);
        GridLayout grid = widgetGrid;
        grid.setColumnCount(4);
        scrollView.addView(grid, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));


        View.OnLongClickListener addWidgetLongPress =
                new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                view.performHapticFeedback(
                        android.view.HapticFeedbackConstants.LONG_PRESS);
                showWidgetPicker();
                return true;
            }
        };
        return page;
    }

    private View createTestSlot(int columns, int rows, int cell,
                                boolean empty) {
        TextView slot = createText(empty ? "+" : columns + "x" + rows,
                empty ? 24 : 16, false);
        slot.setGravity(Gravity.CENTER);
        slot.setAlpha(empty ? 0.55f : 0.8f);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(16));
        if (empty) {
            background.setStroke(dp(1), Color.argb(120, 128, 128, 128),
                    dp(6), dp(4));
        } else {
            background.setColor(Color.argb(35, 128, 128, 128));
        }
        slot.setBackground(background);

        slot.setClickable(empty);
        if (empty) {
            slot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Toast.makeText(MainActivity.this, "Empty slot 1x2",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }

        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = cell * columns - dp(8);
        params.height = cell * rows - dp(8);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, columns);
        params.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, rows);
        slot.setLayoutParams(params);
        return slot;
    }

    // ---------- Halaman Beranda ----------

    private View createHomePage() {
        LinearLayout page = createPage();

        homeSearch = createSearchInput();
        page.addView(homeSearch, createSearchParams());

        homeSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (!suppressSearchWatcher && text.length() > 0) {
                    openDrawerWithQuery(text.toString(), false);
                }
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        });

        View spacer = new View(this);
        page.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        spacer.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                showHomeMenu();
                return true;
            }
        });

final GestureDetector tapDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
        @Override
        public boolean onDoubleTap(MotionEvent e) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                Toast.makeText(MainActivity.this,
                        R.string.double_tap_sleep_unsupported,
                        Toast.LENGTH_SHORT).show();
                return true;
            }
            if (!LockAccessibilityService.kunciLayarSekarang()) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
            return true;
        }
});

spacer.setOnTouchListener(new View.OnTouchListener() {
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        tapDetector.onTouchEvent(event);
        return false;
    }
});


        GridLayout dock = createGrid();
        dock.setPadding(dp(8), dp(8), dp(8), dp(8));
        page.addView(dock, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        List<HomeEntry> homeEntries = getHomeEntries();

        if (homeEntries.size() == 0) {
            dock.addView(createEmptyText(getString(R.string.dock_empty)));
        } else {
            for (int i = 0; i < homeEntries.size(); i++) {
                HomeEntry entry = homeEntries.get(i);
                dock.addView(createAppGridItem(entry.label, entry.app));
            }
        }

        return page;
    }

    // ---------- Halaman drawer ----------

    private View createDrawerPage() {
        LinearLayout page = createPage();
        page.setBackgroundColor(Color.argb(70, 0, 0, 0));

        drawerSearch = createSearchInput();
        page.addView(drawerSearch, createSearchParams());

        drawerSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (!suppressSearchWatcher) {
                    refreshDrawer(text.toString());
                }
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        });

        ScrollView scrollView = new ScrollView(this);
        page.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        drawerList = createGrid();
        scrollView.addView(drawerList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        return page;
    }

    private void openDrawerWithQuery(String query, final boolean resetKeyboard) {
        suppressSearchWatcher = true;
        drawerSearch.setText(query);
        drawerSearch.setSelection(query.length());
        suppressSearchWatcher = false;

        refreshDrawer(query);
        transferringSearch = true;
        goToPage(PAGE_DRAWER, true);
        transferringSearch = false;

        drawerSearch.setCursorVisible(true);
        drawerSearch.requestFocus();
        drawerSearch.postDelayed(new Runnable() {
            @Override
            public void run() {
                drawerSearch.requestFocus();
                InputMethodManager imm = (InputMethodManager)
                        getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    if (!resetKeyboard) {
                        imm.showSoftInput(drawerSearch,
                                InputMethodManager.SHOW_FORCED);
                        return;
                    }
                    imm.hideSoftInputFromWindow(
                            drawerSearch.getWindowToken(), 0);
                    drawerSearch.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            drawerSearch.requestFocus();
                            InputMethodManager imm2 = (InputMethodManager)
                                    getSystemService(Context.INPUT_METHOD_SERVICE);
                            if (imm2 != null) {
                                imm2.showSoftInput(drawerSearch,
                                        InputMethodManager.SHOW_FORCED);
                            }
                        }
                    }, 120);
                }
            }
        }, 650);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager)
                getSystemService(Context.INPUT_METHOD_SERVICE);
        View focused = getCurrentFocus();
        if (focused == null) {
            focused = drawerSearch;
        }
        if (imm != null && focused != null) {
            imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
    }

    private EditText createSearchInput() {
        EditText searchInput = new EditText(this) {
            @Override
            public boolean onKeyPreIme(int keyCode, android.view.KeyEvent event) {
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                        && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                    postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            setCursorVisible(false);
                        }
                    }, 80);
                    android.view.View parent = (android.view.View) getParent();
                    clearFocus();
                    if (parent != null) {
                        parent.requestFocus();
                    }
                }
                return super.onKeyPreIme(keyCode, event);
            }
            @Override
            public boolean onTouchEvent(android.view.MotionEvent event) {
                if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    setCursorVisible(true);
                }
                return super.onTouchEvent(event);
            }
        };
        searchInput.setSingleLine(true);
        searchInput.setGravity(Gravity.CENTER);
        searchInput.setHint(getString(R.string.search_hint));
        searchInput.setCursorVisible(false);
        android.app.UiModeManager um = (android.app.UiModeManager)
                getSystemService(android.content.Context.UI_MODE_SERVICE);
        boolean dark = um != null
                && um.getNightMode() == android.app.UiModeManager.MODE_NIGHT_YES;

        int textColor;
        int hintColor;
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            textColor = getColor(dark
                    ? android.R.color.system_accent1_200
                    : android.R.color.system_accent1_700);
            hintColor = getColor(dark
                    ? android.R.color.system_neutral1_400
                    : android.R.color.system_neutral1_500);
        } else {
            textColor = dark ? Color.WHITE : Color.BLACK;
            hintColor = dark ? 0xFFAAAAAA : 0xFF666666;
        }

        searchInput.setTextColor(textColor);
        searchInput.setHintTextColor(hintColor);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        searchInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        applyDrawableBackground(searchInput, "bg_input");
        return searchInput;
    }

    private LinearLayout.LayoutParams createSearchParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(24);
        params.bottomMargin = dp(12);
        return params;
    }

    private void refreshDrawer(String query) {
        if (drawerList == null) {
            return;
        }

        drawerList.removeAllViews();

        String normalizedQuery = query == null ? "" : query.trim().toLowerCase();
        int visibleCount = 0;

        for (int i = 0; i < allApps.size(); i++) {
            AppEntry app = allApps.get(i);

            if (normalizedQuery.length() > 0
                    && !app.label.toLowerCase().contains(normalizedQuery)) {
                continue;
            }

            drawerList.addView(createAppGridItem(app.label, app));
            visibleCount++;
        }

        if (visibleCount == 0) {
            drawerList.addView(createEmptyText(getString(R.string.no_apps_found)));

            if (normalizedQuery.length() > 0) {
                Intent marketIntent = new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("market://search?q="
                                + android.net.Uri.encode(query.trim()) + "&c=apps"));
                if (marketIntent.resolveActivity(getPackageManager()) != null) {
                    drawerList.addView(createStoreButton(
                            getString(R.string.search_store), null, query.trim()));
                }
                drawerList.addView(createStoreButton(
                        getString(R.string.search_web), "web", query.trim()));
            }
    }
}

    // ---------- Komponen bersama ----------

    private GridLayout createGrid() {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        return grid;
    }

    private TextView createEmptyText(String text) {
        TextView empty = createText(text, 16, false);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0;
        params.columnSpec = GridLayout.spec(0, 4, 1f);
        empty.setGravity(Gravity.CENTER);
        empty.setLayoutParams(params);
        return empty;
    }

    private View createStoreButton(String label, final String storePackage,
                                   final String query) {
        TextView button = createText(label, 16, true);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0;
        params.columnSpec = GridLayout.spec(0, 4, 1f);
        params.setMargins(dp(16), dp(6), dp(16), dp(6));
        button.setLayoutParams(params);
        button.setBackgroundResource(R.drawable.btn_pill_dynamic);
        button.setShadowLayer(0, 0, 0, 0);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                String encoded = android.net.Uri.encode(query);
                if ("web".equals(storePackage)) {
                    Intent search = new Intent(Intent.ACTION_WEB_SEARCH);
                    search.putExtra(android.app.SearchManager.QUERY, query);
                    try {
                        startActivity(search);
                    } catch (Exception e) {
                                try {
                                    startActivity(new Intent(Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://duckduckgo.com/?q=" + encoded)));
                                } catch (Exception e2) {
                                    android.widget.Toast.makeText(v.getContext(),
                                            getString(R.string.no_browser),
                                            android.widget.Toast.LENGTH_SHORT).show();
                                }
                            }
                    return;
                }
                String uri = "market://search?q=" + encoded + "&c=apps";
                Intent intent = new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse(uri));
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    String web = "https://play.google.com/store/search?q=" + encoded + "&c=apps";
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            android.net.Uri.parse(web)));
                }
            }
        });
        return button;
    }
    private View createAppGridItem(String displayLabel, final AppEntry app) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(dp(6), dp(12), dp(6), dp(12));
        item.setClickable(true);
        item.setFocusable(true);

        ImageView iconView = new ImageView(this);
        if (getSharedPreferences("settings", MODE_PRIVATE).getBoolean("circular_icons", false)) {
            iconView.setImageBitmap(getCircularIcon(app));
        } else {
            iconView.setImageDrawable(app.icon);
        }
        iconView.setContentDescription(displayLabel);
        item.addView(iconView, new LinearLayout.LayoutParams(dp(52), dp(52)));

        TextView label = createText(displayLabel, 12, false);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);

        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(6);
        item.addView(label, labelParams);

        item.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                launchApp(app);
            }
        });
        item.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                showAppMenu(app);
                return true;
            }
        });
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0;
        params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        item.setLayoutParams(params);

        return item;
    }
    private void showHomeMenu() {
        new android.app.AlertDialog.Builder(this, R.style.DialogTheme)
                .setItems(new CharSequence[]{
                        getString(R.string.wallpaper),
                        getString(R.string.icon_shape), getString(R.string.launcher_info)},
                        new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog,
                                        int which) {
			if (which == 0) {
			    chooseWallpaper();
			} else if (which == 2) {
                            Intent intent = new Intent(
                                    android.provider.Settings
                                    .ACTION_APPLICATION_DETAILS_SETTINGS);
                            intent.setData(Uri.parse(
                                    "package:" + getPackageName()));
                            startActivity(intent);
	                } else {
        	            chooseIconShape();
	                }
                    }
                })
                .show();
    }
private void chooseIconShape() {
    boolean circular = getSharedPreferences("settings", MODE_PRIVATE)
            .getBoolean("circular_icons", false);
    CharSequence[] items = new CharSequence[]{
            getString(R.string.icon_shape_system),
            getString(R.string.icon_shape_circle)
    };
    new android.app.AlertDialog.Builder(this, R.style.DialogTheme)
            .setTitle(R.string.icon_shape)
            .setSingleChoiceItems(items, circular ? 1 : 0,
                    new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(
                                android.content.DialogInterface dialog,
                                int which) {
                            getSharedPreferences("settings", MODE_PRIVATE)
                                    .edit()
                                    .putBoolean("circular_icons", which == 1)
                                    .apply();
                            dialog.dismiss();
                            recreate();
                        }
                    })
            .show();
}
    private void chooseWallpaper() {
        try {
            Intent intent = new Intent(Intent.ACTION_SET_WALLPAPER);
            startActivity(Intent.createChooser(intent,
                    getString(R.string.wallpaper)));
        } catch (android.content.ActivityNotFoundException e) {
        }
    }

    private void showAppMenu(final AppEntry app) {
        final java.util.List<android.content.pm.ShortcutInfo> shortcuts =
                new java.util.ArrayList<android.content.pm.ShortcutInfo>();
        final java.util.List<String> labels =
                new java.util.ArrayList<String>();

        if (android.os.Build.VERSION.SDK_INT >= 25) {
            try {
                android.content.pm.LauncherApps launcherApps =
                        (android.content.pm.LauncherApps)
                        getSystemService(Context.LAUNCHER_APPS_SERVICE);
                android.content.pm.LauncherApps.ShortcutQuery query =
                        new android.content.pm.LauncherApps.ShortcutQuery();
                query.setPackage(app.packageName);
                query.setQueryFlags(
                        android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                        | android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                java.util.List<android.content.pm.ShortcutInfo> found =
                        launcherApps.getShortcuts(query,
                                android.os.Process.myUserHandle());
                if (found != null) {
                    for (int i = 0; i < found.size(); i++) {
                        android.content.pm.ShortcutInfo s = found.get(i);
                        if (s.isEnabled() && s.getShortLabel() != null) {
                            shortcuts.add(s);
                            labels.add(s.getShortLabel().toString());
                        }
                    }
                }
            } catch (Exception e) {
                shortcuts.clear();
                labels.clear();
            }
        }

        final int shortcutCount = labels.size();
        labels.add(getString(R.string.app_info));
        labels.add(getString(R.string.uninstall));

        new android.app.AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(app.label)
                .setItems(labels.toArray(new CharSequence[labels.size()]),
                        new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog,
                                        int which) {
                        if (which < shortcutCount) {
                            android.content.pm.LauncherApps launcherApps =
                                    (android.content.pm.LauncherApps)
                                    getSystemService(Context.LAUNCHER_APPS_SERVICE);
                            launcherApps.startShortcut(
                                    shortcuts.get(which), null, null);
                        } else if (which == shortcutCount) {
                            Intent intent = new Intent(
                                    android.provider.Settings
                                            .ACTION_APPLICATION_DETAILS_SETTINGS);
                            intent.setData(Uri.parse(
                                    "package:" + app.packageName));
                            startActivity(intent);
                        } else {
                            Intent intent = new Intent(Intent.ACTION_DELETE);
                            intent.setData(Uri.parse(
                                    "package:" + app.packageName));
                            startActivity(intent);
                        }
                    }
                })
                .show();
    }

    private List<HomeEntry> getHomeEntries() {
        List<HomeEntry> entries = new ArrayList<HomeEntry>();

        addHomeEntry(entries,
                new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")));

        addHomeEntry(entries,
                new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));

        addHomeEntry(entries,
                new Intent(Intent.ACTION_VIEW,
                        ContactsContract.Contacts.CONTENT_URI));

        Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://example.com"));
        browserIntent.addCategory(Intent.CATEGORY_BROWSABLE);
        addHomeEntry(entries, browserIntent);

        return entries;
    }

    private void addHomeEntry(List<HomeEntry> entries, Intent intent) {
        AppEntry app = findFirstLaunchableHandler(intent);
        if (app != null) {
            entries.add(new HomeEntry(app.label, app));
        }
    }

    private AppEntry findFirstLaunchableHandler(Intent intent) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> matches =
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY);

        for (int i = 0; i < matches.size(); i++) {
            ResolveInfo match = matches.get(i);
            String packageName = match.activityInfo.packageName;

            if (packageName.equals(getPackageName())) {
                continue;
            }

            Intent launchIntent = pm.getLaunchIntentForPackage(packageName);
            if (launchIntent == null) {
                continue;
            }

            try {
                ApplicationInfo applicationInfo =
                        pm.getApplicationInfo(packageName, 0);
                String label = pm.getApplicationLabel(applicationInfo).toString();
                Drawable icon = pm.getApplicationIcon(applicationInfo);
                return new AppEntry(packageName, label, icon, launchIntent);
            } catch (PackageManager.NameNotFoundException exception) {
            }
        }
        return null;
    }

    private List<AppEntry> getAllLauncherApps() {
        List<AppEntry> apps = new ArrayList<AppEntry>();
        Set<String> seenPackages = new HashSet<String>();
        PackageManager pm = getPackageManager();

        Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> matches = pm.queryIntentActivities(launcherIntent, 0);

        for (int i = 0; i < matches.size(); i++) {
            ResolveInfo match = matches.get(i);
            String packageName = match.activityInfo.packageName;

            if (packageName.equals(getPackageName())
                    || seenPackages.contains(packageName)) {
                continue;
            }

            Intent launchIntent = pm.getLaunchIntentForPackage(packageName);
            if (launchIntent == null) {
                continue;
            }

            try {
                ApplicationInfo applicationInfo =
                        pm.getApplicationInfo(packageName, 0);
                String label = pm.getApplicationLabel(applicationInfo).toString();
                Drawable icon = pm.getApplicationIcon(applicationInfo);

                apps.add(new AppEntry(packageName, label, icon, launchIntent));
                seenPackages.add(packageName);
            } catch (PackageManager.NameNotFoundException exception) {
            }
        }

        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry first, AppEntry second) {
                return first.label.compareToIgnoreCase(second.label);
            }
        });

        return apps;
    }

    private void launchApp(AppEntry app) {
        hideKeyboard();
        try {
            startActivity(app.launchIntent);
        } catch (Exception exception) {
            Toast.makeText(this, getString(R.string.app_cannot_open),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout createPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(20), dp(18), dp(12));
        page.setBackgroundColor(Color.TRANSPARENT);
        return page;
    }

    private TextView createText(String text, float sizeSp, boolean bold) {
        TextView textView = new TextView(this);
        textView.setText(text);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        textView.setTextColor(Color.WHITE);
        textView.setShadowLayer(dp(2), 0, dp(1), Color.argb(160, 0, 0, 0));

        if (bold) {
            textView.setTypeface(android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD);
        }
        return textView;
    }

    private void applyDrawableBackground(View view, String drawableName) {
        int drawableId = getResources().getIdentifier(
                drawableName, "drawable", getPackageName());

        if (drawableId != 0) {
            try {
                view.setBackgroundDrawable(getResources().getDrawable(drawableId));
                return;
            } catch (Exception exception) {
            }
        }

        view.setBackgroundColor(Color.argb(90, 0, 0, 0));
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return (int) (value * density + 0.5f);
    }

    // ---------- Autostart ----------

    public static class BootReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
        }
    }

    // ---------- Asisten ----------

    public static class AssistantService
            extends android.service.voice.VoiceInteractionService {
        @Override
        public void onCreate() {
            super.onCreate();
        }
        @Override
        public void onReady() {
            super.onReady();
        }
    }

    public static class AssistantSessionService
            extends android.service.voice.VoiceInteractionSessionService {
        @Override
        public android.service.voice.VoiceInteractionSession
                onNewSession(android.os.Bundle args) {
            return new AssistantSession(this);
        }
    }

    public static class AssistantSession
            extends android.service.voice.VoiceInteractionSession {
        AssistantSession(Context context) {
            super(context);
        }
        @Override
        public void onCreate() {
            super.onCreate();
            if (android.os.Build.VERSION.SDK_INT >= 26) setUiEnabled(false);
        }
        @Override
        public void onShow(android.os.Bundle args, int showFlags) {
            super.onShow(args, showFlags);
            Intent intent = new Intent(getContext(), MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra("open_search", true);
            getContext().startActivity(intent);
            new android.os.Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() { finish(); }
                }, 500);
        }
        @Override
        public void onHandleAssist(
		android.os.Bundle data,
                android.app.assist.AssistStructure structure,
                android.app.assist.AssistContent content) {
            Intent intent = new Intent(getContext(), MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra("open_search", true);
            getContext().startActivity(intent);
            new android.os.Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() { finish(); }
                }, 500);
        }
    }

    public static class AssistantRecognitionService
            extends android.speech.RecognitionService {
        @Override
        protected void onStartListening(Intent recognizerIntent,
                Callback listener) {
        }

        @Override
        protected void onCancel(Callback listener) {
        }

        @Override
        protected void onStopListening(Callback listener) {
        }
    }
}
