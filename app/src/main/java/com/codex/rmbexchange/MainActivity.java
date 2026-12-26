package com.codex.rmbexchange;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int INK = Color.rgb(30, 42, 39);
    private static final int MUTED = Color.rgb(105, 119, 113);
    private static final int TEAL = Color.rgb(14, 124, 102);
    private static final int TEAL_DARK = Color.rgb(8, 91, 74);
    private static final int MINT = Color.rgb(227, 243, 237);
    private static final int SURFACE = Color.rgb(255, 255, 255);
    private static final int BORDER = Color.rgb(222, 230, 225);
    private static final int BACKGROUND = Color.rgb(245, 247, 244);
    private static final int ROW_NEUTRAL = Color.rgb(242, 245, 243);
    private static final String RATES_URL = "https://open.er-api.com/v6/latest/USD";

    private final Map<String, Double> cnyPerUnit = new LinkedHashMap<>();
    private final Map<String, String> currencyNames = new LinkedHashMap<>();
    private final Map<String, TextView> marketRateViews = new LinkedHashMap<>();
    private final List<String> activeCodes = new ArrayList<>();
    private final JSONArray history = new JSONArray();

    private EditText amountInput;
    private TextView fromPrefix;
    private TextView fromLabel;
    private TextView toLabel;
    private TextView resultValue;
    private TextView rateHint;
    private TextView footnote;
    private LinearLayout marketList;
    private LinearLayout historyList;
    private String fromCode = "USD";
    private String toCode = "CNY";
    private String savedAmount = "100";
    private final Handler debounce = new Handler(Looper.getMainLooper());
    private Runnable pendingRecord;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureRates();
        buildCatalog();
        loadPersisted();
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        setContentView(buildScreen());
        fetchRates();
    }

    private void configureRates() {
        cnyPerUnit.put("CNY", 1.0);
        cnyPerUnit.put("USD", 6.688);
        cnyPerUnit.put("JPY", 0.04144);
        cnyPerUnit.put("TRY", 0.13053);
    }

    private void buildCatalog() {
        String[][] catalog = {
                {"CNY", "人民币"}, {"USD", "美元"}, {"EUR", "欧元"}, {"GBP", "英镑"},
                {"JPY", "日元"}, {"HKD", "港币"}, {"KRW", "韩元"}, {"SGD", "新加坡元"},
                {"TWD", "新台币"}, {"AUD", "澳大利亚元"}, {"CAD", "加拿大元"}, {"CHF", "瑞士法郎"},
                {"THB", "泰铢"}, {"MYR", "马来西亚林吉特"}, {"PHP", "菲律宾比索"}, {"IDR", "印尼盾"},
                {"VND", "越南盾"}, {"INR", "印度卢比"}, {"RUB", "俄罗斯卢布"}, {"NZD", "新西兰元"},
                {"SEK", "瑞典克朗"}, {"NOK", "挪威克朗"}, {"DKK", "丹麦克朗"}, {"MXN", "墨西哥比索"},
                {"BRL", "巴西雷亚尔"}, {"BOB", "玻利维亚诺"}, {"ZAR", "南非兰特"}, {"AED", "阿联酋迪拉姆"}, {"SAR", "沙特里亚尔"},
                {"TRY", "土耳其里拉"}, {"KZT", "哈萨克斯坦坚戈"},
        };
        for (String[] entry : catalog) currencyNames.put(entry[0], entry[1]);
    }

    private void loadPersisted() {
        android.content.SharedPreferences prefs = getSharedPreferences("rmb_exchange", MODE_PRIVATE);
        String saved = prefs.getString("currencies", "");
        activeCodes.clear();
        if (!saved.isEmpty()) {
            for (String code : saved.split(",")) {
                if (currencyNames.containsKey(code)) activeCodes.add(code);
            }
        }
        if (activeCodes.isEmpty()) {
            activeCodes.addAll(java.util.Arrays.asList("CNY", "USD", "EUR", "GBP", "JPY", "PHP", "TRY"));
        }
        if (!activeCodes.contains("CNY")) activeCodes.add(0, "CNY");
        String savedFrom = prefs.getString("from", "USD");
        String savedTo = prefs.getString("to", "CNY");
        if (currencyNames.containsKey(savedFrom)) fromCode = savedFrom;
        if (currencyNames.containsKey(savedTo)) toCode = savedTo;
        if (fromCode.equals(toCode)) {
            fromCode = "USD";
            toCode = "CNY";
        }
        String savedAmt = prefs.getString("amount", "100");
        try {
            Double.parseDouble(savedAmt);
            savedAmount = savedAmt;
        } catch (NumberFormatException ignored) { }
        try {
            JSONArray arr = new JSONArray(prefs.getString("history", "[]"));
            for (int i = 0; i < arr.length(); i++) history.put(arr.getJSONObject(i));
        } catch (Exception ignored) { }
    }

    private void persistCurrencies() {
        android.content.SharedPreferences prefs = getSharedPreferences("rmb_exchange", MODE_PRIVATE);
        prefs.edit().putString("currencies", String.join(",", activeCodes)).apply();
    }

    private void saveState() {
        android.content.SharedPreferences prefs = getSharedPreferences("rmb_exchange", MODE_PRIVATE);
        prefs.edit().putString("from", fromCode)
                .putString("to", toCode)
                .putString("amount", amountInput == null ? "100" : amountInput.getText().toString())
                .apply();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveState();
    }

    private void persistHistory() {
        android.content.SharedPreferences prefs = getSharedPreferences("rmb_exchange", MODE_PRIVATE);
        prefs.edit().putString("history", history.toString()).apply();
    }

    private View buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        LinearLayout page = column(20, 0, 20, 28);
        page.setPadding(dp(18), dp(10), dp(18), dp(14));
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            page.setPadding(dp(18), insets.getSystemWindowInsetTop() + dp(10), dp(18),
                    insets.getSystemWindowInsetBottom() + dp(14));
            return insets.consumeSystemWindowInsets();
        });

        LinearLayout topBar = row(0, 0, 0, 0);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("汇率换算", 25, INK, true);
        topBar.addView(brand, new LinearLayout.LayoutParams(0, dp(42), 1f));
        TextView livePill = text("今日汇率", 12, TEAL_DARK, true);
        livePill.setGravity(Gravity.CENTER);
        livePill.setPadding(dp(13), 0, dp(13), 0);
        livePill.setBackground(round(MINT, 40));
        topBar.addView(livePill, new LinearLayout.LayoutParams(-2, dp(32)));
        page.addView(topBar, params(0, -2, 0, 0, 0, 0));

        TextView subtitle = text("快速、清晰地看懂你的每一笔换算", 14, MUTED, false);
        page.addView(subtitle, params(0, -2, 0, 0, 0, 4));

        LinearLayout converterCard = column(0, 0, 0, 0);
        converterCard.setPadding(dp(12), dp(9), dp(12), dp(9));
        converterCard.setBackground(round(SURFACE, 22));
        page.addView(converterCard, params(0, -2, 0, 10, 0, 0));

        TextView amountLabel = text("输入金额", 12, MUTED, true);
        converterCard.addView(amountLabel, params(0, -2, 0, 0, 0, 5));
        LinearLayout amountField = row(dp(14), 0, dp(14), 0);
        amountField.setGravity(Gravity.CENTER_VERTICAL);
        amountField.setBackground(fieldBackground());
        fromPrefix = text("USD", 14, TEAL_DARK, true);
        amountField.addView(fromPrefix, new LinearLayout.LayoutParams(-2, -2));
        amountInput = new EditText(this);
        amountInput.setText(savedAmount);
        amountInput.setHint("请输入金额");
        amountInput.setHintTextColor(Color.rgb(168, 178, 173));
        amountInput.setTextSize(22);
        amountInput.setTextColor(INK);
        amountInput.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        amountInput.setSingleLine(true);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        amountInput.setBackgroundColor(Color.TRANSPARENT);
        amountInput.setPadding(dp(10), 0, dp(2), 0);
        amountField.addView(amountInput, new LinearLayout.LayoutParams(0, -1, 1f));
        converterCard.addView(amountField, new LinearLayout.LayoutParams(-1, dp(54)));

        LinearLayout directionRow = row(0, 0, 0, 0);
        directionRow.setGravity(Gravity.CENTER_VERTICAL);
        fromLabel = text(labelOf(fromCode), 14, INK, true);
        directionRow.addView(fromLabel, new LinearLayout.LayoutParams(0, dp(40), 1f));
        TextView swap = text("↕", 20, TEAL_DARK, true);
        swap.setGravity(Gravity.CENTER);
        swap.setBackground(round(MINT, 15));
        swap.setContentDescription("交换方向");
        swap.setOnClickListener(v -> {
            String f = fromCode;
            fromCode = toCode;
            toCode = f;
            refreshDirection();
            updateConversion();
            recordCurrent();
        });
        LinearLayout.LayoutParams swapParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        swapParams.setMargins(dp(8), 0, dp(8), 0);
        directionRow.addView(swap, swapParams);
        toLabel = text(labelOf(toCode), 14, INK, true);
        toLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        directionRow.addView(toLabel, new LinearLayout.LayoutParams(0, dp(40), 1f));
        converterCard.addView(directionRow, params(0, -2, 0, 10, 0, 0));

        resultValue = text("", 22, TEAL_DARK, true);
        resultValue.setGravity(Gravity.END);
        converterCard.addView(resultValue, params(0, dp(30), 0, 3, 0, 0));
        rateHint = text("", 12, MUTED, false);
        rateHint.setGravity(Gravity.END);
        converterCard.addView(rateHint, params(0, -2, 0, 3, 0, 0));

        amountInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateConversion();
                scheduleRecord();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        TextView quickTitle = text("快捷金额", 13, MUTED, true);
        page.addView(quickTitle, params(0, -2, 0, 10, 0, 5));
        LinearLayout quickRow = row(0, 0, 0, 0);
        String[] quickValues = {"100", "500", "1,000", "5,000"};
        for (String value : quickValues) {
            TextView quick = text(value, 13, INK, true);
            quick.setGravity(Gravity.CENTER);
            quick.setBackground(round(SURFACE, 12));
            quick.setOnClickListener(v -> {
                amountInput.setText(((TextView) v).getText().toString().replace(",", ""));
                updateConversion();
                recordCurrent();
            });
            LinearLayout.LayoutParams qParams = new LinearLayout.LayoutParams(0, dp(34), 1f);
            if (quickRow.getChildCount() > 0) qParams.setMargins(dp(7), 0, 0, 0);
            quickRow.addView(quick, qParams);
        }
        page.addView(quickRow);

        LinearLayout marketHeader = row(0, 0, 0, 0);
        TextView marketTitle = text("当前行情 · 点行切换 · 长按删除", 15, INK, true);
        marketHeader.addView(marketTitle, new LinearLayout.LayoutParams(0, dp(32), 1f));
        page.addView(marketHeader, params(0, -2, 0, 13, 0, 5));

        LinearLayout marketCard = column(0, 0, 0, 0);
        marketCard.setPadding(dp(10), dp(3), dp(10), dp(3));
        marketCard.setBackground(round(SURFACE, 18));
        marketList = column(0, 0, 0, 0);
        marketCard.addView(marketList);
        TextView addButton = text("＋ 添加币种", 13, TEAL_DARK, true);
        addButton.setGravity(Gravity.CENTER);
        addButton.setBackground(round(MINT, 12));
        addButton.setOnClickListener(v -> showAddCurrencyDialog());
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-1, dp(38));
        addParams.setMargins(dp(6), dp(4), dp(6), dp(6));
        marketCard.addView(addButton, addParams);
        page.addView(marketCard);
        rebuildMarket();

        LinearLayout historyHeader = row(0, 0, 0, 0);
        TextView historyTitle = text("查询记录", 15, INK, true);
        historyHeader.addView(historyTitle, new LinearLayout.LayoutParams(0, dp(32), 1f));
        TextView clearButton = text("清空", 12, MUTED, false);
        clearButton.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        clearButton.setPadding(dp(10), 0, dp(2), 0);
        clearButton.setOnClickListener(v -> {
            if (history.length() == 0) return;
            while (history.length() > 0) history.remove(0);
            persistHistory();
            rebuildHistory();
            Toast.makeText(this, "已清空查询记录", Toast.LENGTH_SHORT).show();
        });
        historyHeader.addView(clearButton, new LinearLayout.LayoutParams(-2, dp(32)));
        page.addView(historyHeader, params(0, -2, 0, 13, 0, 5));

        LinearLayout historyCard = column(0, 0, 0, 0);
        historyCard.setPadding(dp(10), dp(4), dp(10), dp(4));
        historyCard.setBackground(round(SURFACE, 18));
        historyList = column(0, 0, 0, 0);
        historyCard.addView(historyList);
        page.addView(historyCard);
        rebuildHistory();

        footnote = text("实时汇率 · 获取中…", 10, MUTED, false);
        footnote.setGravity(Gravity.CENTER);
        page.addView(footnote, params(0, -2, 0, 7, 0, 0));
        updateConversion();
        return scroll;
    }

    private String labelOf(String code) {
        String name = currencyNames.get(code);
        return (name == null ? code : name) + " " + code;
    }

    private void refreshDirection() {
        fromPrefix.setText(fromCode);
        fromLabel.setText(labelOf(fromCode));
        toLabel.setText(labelOf(toCode));
        rebuildMarket();
        saveState();
    }

    private void rebuildMarket() {
        if (marketList == null) return;
        marketList.removeAllViews();
        marketRateViews.clear();
        for (String code : activeCodes) {
            LinearLayout row = row(0, 0, 0, 0);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), 0, dp(4), 0);
            boolean isFrom = code.equals(fromCode);
            boolean isTo = code.equals(toCode);
            if (isFrom) row.setBackground(round(MINT, 12));
            else if (isTo) row.setBackground(round(ROW_NEUTRAL, 12));

            TextView codeView = text(code, 13, isFrom ? TEAL_DARK : INK, true);
            codeView.setGravity(Gravity.CENTER);
            codeView.setBackground(round(isFrom ? SURFACE : ROW_NEUTRAL, 9));
            row.addView(codeView, new LinearLayout.LayoutParams(dp(44), dp(30)));

            TextView nameView = text(labelOf(code), 14, INK, false);
            nameView.setSingleLine(true);
            row.addView(nameView, new LinearLayout.LayoutParams(0, dp(30), 6f));

            Double rate = cnyPerUnit.get(code);
            TextView rateView = text(rate == null ? "--" : formatRate(rate), 14, INK, true);
            marketRateViews.put(code, rateView);
            rateView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            rateView.setSingleLine(true);
            row.addView(rateView, new LinearLayout.LayoutParams(0, dp(30), 3f));

            TextView hintView = text(isFrom ? "转入" : (isTo ? "转出目标" : ""), 11, MUTED, false);
            hintView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            hintView.setSingleLine(true);
            row.addView(hintView, new LinearLayout.LayoutParams(dp(64), dp(30)));

            row.setOnClickListener(v -> selectCurrency(code));
            row.setOnLongClickListener(v -> {
                if (code.equals("CNY")) {
                    Toast.makeText(this, "人民币是基准币种，不可删除", Toast.LENGTH_SHORT).show();
                    return true;
                }
                activeCodes.remove(code);
                if (code.equals(fromCode)) fromCode = activeCodes.contains("USD") ? "USD" : activeCodes.get(0);
                if (code.equals(toCode)) toCode = "CNY";
                if (fromCode.equals(toCode) && !fromCode.equals("CNY")) toCode = "CNY";
                persistCurrencies();
                refreshDirection();
                updateConversion();
                saveState();
                Toast.makeText(this, "已删除：" + labelOf(code), Toast.LENGTH_SHORT).show();
                return true;
            });
            marketList.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        }
    }

    private void selectCurrency(String code) {
        if (!code.equals(toCode)) recordCurrent();
        fromCode = code;
        if (code.equals(toCode)) toCode = "CNY";
        refreshDirection();
        updateConversion();
        recordCurrent();
        Toast.makeText(this, "已切换：" + labelOf(code), Toast.LENGTH_SHORT).show();
    }

    private void showAddCurrencyDialog() {
        List<String> options = new ArrayList<>();
        for (String code : currencyNames.keySet()) {
            if (!activeCodes.contains(code)) options.add(code);
        }
        if (options.isEmpty()) {
            Toast.makeText(this, "常用币种已全部添加", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] codes = options.toArray(new String[0]);
        final String[] labels = new String[codes.length];
        for (int i = 0; i < codes.length; i++) labels[i] = labelOf(codes[i]);
        new AlertDialog.Builder(this)
                .setTitle("添加币种")
                .setItems(labels, (dialog, which) -> {
                    String code = codes[which];
                    activeCodes.add(code);
                    persistCurrencies();
                    rebuildMarket();
                    updateMarketRows();
                    saveState();
                    Toast.makeText(this, "已添加：" + labelOf(code), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void scheduleRecord() {
        if (pendingRecord != null) debounce.removeCallbacks(pendingRecord);
        pendingRecord = this::recordCurrent;
        debounce.postDelayed(pendingRecord, 900);
    }

    private void recordCurrent() {
        if (amountInput == null || resultValue == null) return;
        String raw = amountInput.getText().toString().replace(",", "").trim();
        double amount;
        try {
            amount = raw.isEmpty() ? 0 : Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return;
        }
        if (amount <= 0) return;
        Double converted = convert(amount, fromCode, toCode);
        if (converted == null) return;
        try {
            if (history.length() > 0) {
                JSONObject top = history.optJSONObject(history.length() - 1);
                if (top != null && top.optDouble("a", -1) == amount
                        && top.optString("f").equals(fromCode) && top.optString("t").equals(toCode)) {
                    history.remove(history.length() - 1);
                }
            }
            JSONObject entry = new JSONObject();
            entry.put("a", amount);
            entry.put("f", fromCode);
            entry.put("t", toCode);
            entry.put("ts", System.currentTimeMillis());
            history.put(entry);
            while (history.length() > 20) history.remove(0);
            persistHistory();
            rebuildHistory();
        } catch (Exception ignored) { }
    }

    private void rebuildHistory() {
        if (historyList == null) return;
        historyList.removeAllViews();
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject entry = history.optJSONObject(i);
            if (entry == null) continue;
            historyList.addView(historyRowView(entry, i));
        }
        if (history.length() == 0) {
            TextView empty = text("暂无记录 · 换算后自动保存", 12, MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(6), 0, dp(6));
            historyList.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private View historyRowView(final JSONObject entry, final int index) {
        LinearLayout row = row(0, 0, 0, 0);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), 0, dp(4), 0);
        double amount = entry.optDouble("a", 0);
        String f = entry.optString("f", "USD");
        String t = entry.optString("t", "CNY");
        Double converted = convert(amount, f, t);

        TextView pairView = text(formatAmountPlain(amount) + " " + labelOf(f), 13, INK, true);
        pairView.setSingleLine(true);
        row.addView(pairView, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView resultView = text(converted == null ? "--" : formatAmount(converted) + " " + t, 13, TEAL_DARK, true);
        resultView.setSingleLine(true);
        resultView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.addView(resultView, new LinearLayout.LayoutParams(-2, -2));

        TextView timeView = text(formatTime(entry.optLong("ts", 0)), 10, MUTED, false);
        timeView.setSingleLine(true);
        timeView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(dp(74), -2);
        timeParams.setMargins(dp(8), 0, 0, 0);
        row.addView(timeView, timeParams);

        row.setOnClickListener(v -> {
            fromCode = f;
            toCode = t;
            amountInput.setText(formatAmountPlain(amount));
            refreshDirection();
            updateConversion();
            Toast.makeText(this, "已恢复该次查询", Toast.LENGTH_SHORT).show();
        });
        row.setOnLongClickListener(v -> {
            history.remove(index);
            persistHistory();
            rebuildHistory();
            Toast.makeText(this, "已删除该条记录", Toast.LENGTH_SHORT).show();
            return true;
        });
        return row;
    }

    private String formatTime(long ts) {
        if (ts <= 0) return "";
        Date date = new Date(ts);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date());
        String thatDay = new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(date);
        if (today.equals(thatDay)) return new SimpleDateFormat("HH:mm", Locale.CHINA).format(date);
        return new SimpleDateFormat("M/d HH:mm", Locale.CHINA).format(date);
    }

    private String formatAmountPlain(double value) {
        if (value == Math.rint(value)) return new DecimalFormat("#,##0").format(value);
        return new DecimalFormat("#,##0.####").format(value);
    }

    private void fetchRates() {
        new Thread(() -> {
            try {
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(RATES_URL).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                java.io.InputStream in = conn.getResponseCode() >= 400 ? conn.getErrorStream() : conn.getInputStream();
                JSONObject json = new JSONObject(readAll(in));
                if (!"success".equals(json.optString("result"))) throw new IllegalStateException(json.optString("result"));
                JSONObject rates = json.getJSONObject("rates");
                double usdCny = rates.getDouble("CNY");
                java.util.Iterator<String> keys = rates.keys();
                while (keys.hasNext()) {
                    String code = keys.next();
                    double perUsd = rates.getDouble(code);
                    if (perUsd > 0) cnyPerUnit.put(code, usdCny / perUsd);
                }
                String updated = new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date());
                runOnUiThread(() -> {
                    updateMarketRows();
                    footnote.setText("实时汇率 · " + updated + " 更新 · open.er-api.com");
                    rebuildMarket();
                    rebuildHistory();
                    updateConversion();
                });
            } catch (Exception e) {
                runOnUiThread(() -> footnote.setText("离线参考汇率 · 实时获取失败"));
            }
        }).start();
    }

    private String readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return new String(bos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
    }

    private void updateMarketRows() {
        for (Map.Entry<String, TextView> entry : marketRateViews.entrySet()) {
            Double value = cnyPerUnit.get(entry.getKey());
            if (value != null && entry.getValue() != null) entry.getValue().setText(formatRate(value));
        }
    }

    private Double convert(double amount, String from, String to) {
        Double fr = cnyPerUnit.get(from);
        Double tr = cnyPerUnit.get(to);
        if (fr == null || tr == null || tr == 0) return null;
        return amount * fr / tr;
    }

    private void updateConversion() {
        if (amountInput == null || resultValue == null) return;
        String raw = amountInput.getText().toString().replace(",", "").trim();
        double amount;
        try {
            amount = raw.isEmpty() ? 0 : Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            amount = 0;
        }
        Double converted = convert(amount, fromCode, toCode);
        resultValue.setText(converted == null ? "--  " + toCode : formatAmount(converted) + "  " + toCode);
        Double oneUnit = convert(1, fromCode, toCode);
        rateHint.setText(oneUnit == null ? "暂无 " + fromCode + " 汇率" : "1 " + fromCode + " = " + formatRate(oneUnit) + " " + toCode);
    }

    private String formatAmount(double value) {
        if (value == 0) return "0.00";
        if (value < 0.01) return new DecimalFormat("0.0000").format(value);
        return new DecimalFormat("#,##0.00").format(value);
    }

    private String formatRate(double value) {
        if (value >= 100) return new DecimalFormat("#,##0.00").format(value);
        return new DecimalFormat("0.0000").format(value);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private LinearLayout column(int left, int top, int right, int bottom) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(left), dp(top), dp(right), dp(bottom));
        return layout;
    }

    private LinearLayout row(int left, int top, int right, int bottom) {
        LinearLayout layout = column(left, top, right, bottom);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    private LinearLayout.LayoutParams params(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width == 0 ? -1 : width, height);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private android.graphics.drawable.GradientDrawable fieldBackground() {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(Color.rgb(248, 250, 248));
        drawable.setCornerRadius(dp(14));
        drawable.setStroke(dp(1), BORDER);
        return drawable;
    }

    private android.graphics.drawable.GradientDrawable round(int color, int radius) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (color == SURFACE) drawable.setStroke(dp(1), BORDER);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
