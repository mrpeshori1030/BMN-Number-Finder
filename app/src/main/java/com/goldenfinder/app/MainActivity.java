package com.goldenfinder.app;

import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.net.http.SslError;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends AppCompatActivity {
    private static final String CFG_URL = "https://raw.githubusercontent.com/mrpeshori1030/BMN-Number-Finder/main/config.json";
    private static final String BMN_URL = "https://www.ufone.com/selfcare/app/buy-sim/buysim.php";
    private WebView webView;
    private LinearLayout webHolder, listContainer, presetContainer, lockOverlay, registerOverlay;
    private EditText etCustom, etManual, etName, etPhone;
    private Button btnHunt, btnWeb, btnFromDt, btnToDt, btnWaLock, btnSearchMan, btnAutoWa;
    private TextView tvStats, tvStatus, tvLive, tvNotice, tvLockTitle, tvLockMsg, tvDev;
    private String mode = "CODE9", selectedMode = "CODE9", fromDate = "ALL", toDate = "ALL", offer = "Classic Offer", waAdmin = "923359005000", devId = "HDY-0000", uName = "", uPhone = "";
    private String activeSearchQ = "";
    private int trialDays = 7, paidDays = 0, dMin = 5200, dMax = 6600, scanned = 0, seqLen = 4, listIdx = 0;
    private boolean hunting = false, webVis = false, locked = false, autoWa = true, busySearch = false, pageReady = false;
    private long seqStart = 2324, seqCur = 2324, seqEnd = 9999999L, loopCnt = 0;
    private final ArrayList<String> seqList = new ArrayList<>();
    private final ArrayList<Button> presetBtns = new ArrayList<>();
    private final ArrayList<String> presetKeys = new ArrayList<>();
    private final ArrayList<String> presetLabels = new ArrayList<>();
    private final ArrayList<String> nums = new ArrayList<>(), dts = new ArrayList<>(), tgs = new ArrayList<>();
    private final ArrayList<Long> tms = new ArrayList<>();
    private final HashSet<String> seen = new HashSet<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private PowerManager.WakeLock wakeLock;

    private final Runnable huntTask = new Runnable() {
        @Override public void run() {
            if (!hunting || locked) return;
            if (!pageReady) {
                tvLive.setText("⏳ Ufone Classic Offer Page Load Ho Raha Hai...");
                h.postDelayed(this, 1500);
                return;
            }
            if (busySearch) {
                h.postDelayed(this, 1200);
                return;
            }
            if (webView != null) { webView.onResume(); webView.resumeTimers(); }
            String q = nextPattern(); loopCnt++;
            tvLive.setText(("CODE9".equals(mode) ? "0330-0337 + 9" : selectedMode) + ": \"" + q + "\" • #" + loopCnt);
            scrapeJS(q, false);
            h.postDelayed(this, dMin + rnd.nextInt(Math.max(500, dMax - dMin)));
        }
    };

    private final Runnable syncTask = new Runnable() {
        @Override public void run() { syncConfig(); h.postDelayed(this, 12000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
            initDevice();
            FrameLayout rootFrame = new FrameLayout(this);
            LinearLayout root = col("#060D1A", 5);

            LinearLayout hdr = col("#12233E", 6); hdr.setBackground(box("#12233E", "#FF6B00", 10));
            LinearLayout r1 = row(0, 0); r1.setGravity(Gravity.CENTER_VERTICAL);
            TextView sim = txt(" SIM ", "#060D1A", 11); sim.setBackground(box("#F5D06F", "#FF6B00", 6)); sim.setPadding(dp(5), dp(2), dp(5), dp(2));
            TextView ttl = txt("  BMN NUMBER FINDER", "#FF7A1A", 15); ttl.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            tvStatus = txt("● TRIAL", "#4ADE80", 11);
            r1.addView(sim); r1.addView(ttl); r1.addView(tvStatus); hdr.addView(r1);

            LinearLayout r2 = row(3, 0); r2.setGravity(Gravity.CENTER_VERTICAL);
            tvDev = txt("ID: " + devId + " | " + remLabel(), "#38BDF8", 11); tvDev.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            btnAutoWa = btn("📲 AUTO-WA: ON", "#15803D", "#4ADE80", 10, 32);
            btnAutoWa.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(32))); btnAutoWa.setPadding(dp(8), 0, dp(8), 0);
            btnAutoWa.setOnClickListener(v -> {
                autoWa = !autoWa;
                btnAutoWa.setText(autoWa ? "📲 AUTO-WA: ON" : "🔕 AUTO-WA: OFF");
                btnAutoWa.setBackground(pressBox(autoWa ? "#15803D" : "#334155", autoWa ? "#4ADE80" : "#94A3B8", 8));
            });
            r2.addView(tvDev); r2.addView(btnAutoWa); hdr.addView(r2);

            tvNotice = txt("My WhatsApp: " + (uPhone.isEmpty() ? "Set Below" : uPhone) + " • Classic Offer", "#F5D06F", 11);
            tvStats = txt("Scanned: 0  |  Saved: 0", "#FFFFFF", 12);
            tvLive = txt("⏳ Ufone Classic Offer Connect Ho Raha Hai...", "#38BDF8", 11);
            hdr.addView(tvNotice); hdr.addView(tvStats); hdr.addView(tvLive);
            root.addView(hdr);

            HorizontalScrollView pScroll = new HorizontalScrollView(this);
            pScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout.LayoutParams psLp = new LinearLayout.LayoutParams(-1, -2); psLp.setMargins(0, dp(4), 0, dp(2));
            pScroll.setLayoutParams(psLp);
            presetContainer = new LinearLayout(this); presetContainer.setOrientation(LinearLayout.VERTICAL);
            pScroll.addView(presetContainer);
            root.addView(pScroll);
            buildPresetButtons();

            LinearLayout cMan = row(1, 3); cMan.setBackground(box("#172554", "#3B82F6", 9)); cMan.setPadding(dp(4), dp(4), dp(4), dp(4));
            etManual = inp("4 se 7 Hindse Manual (e.g. 3658)", "#93C5FD", "#0F172A", "#60A5FA", 44);
            etManual.setInputType(InputType.TYPE_CLASS_NUMBER); etManual.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
            etManual.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1.35f));
            btnSearchMan = btn("🔍 MANUAL FINDER", "#2563EB", "#93C5FD", 12, 44);
            LinearLayout.LayoutParams s7Lp = new LinearLayout.LayoutParams(0, dp(44), 1.0f); s7Lp.setMargins(dp(4), 0, 0, 0); btnSearchMan.setLayoutParams(s7Lp);
            btnSearchMan.setOnClickListener(v -> {
                if (locked) return;
                String d = etManual.getText().toString().trim();
                if (d.length() < 1 || d.length() > 7) { Toast.makeText(this, "1 se 7 hindse likhein!", Toast.LENGTH_SHORT).show(); return; }
                if (hunting) toggleHunt();
                mode = "MANUAL47"; btnSearchMan.setText("⏳ SEARCHING...");
                tvLive.setText("Manual Check: \"" + d + "\" (Classic Offer Par Search...)");
                scrapeJS(d, true);
            });
            cMan.addView(etManual); cMan.addView(btnSearchMan); root.addView(cMan);

            LinearLayout ctrl = col("#0F1D33", 4); ctrl.setBackground(box("#0F1D33", "#334155", 9));
            etCustom = inp("4-7 Hindse (e.g. 2324) ya Custom Series likhein", "#94A3B8", "#162844", "#475569", 40);
            etCustom.setInputType(InputType.TYPE_CLASS_NUMBER); ctrl.addView(etCustom);

            LinearLayout aRow = row(4, 0);
            btnHunt = btn("▶ START AUTO HUNT", "#16A34A", "#4ADE80", 14, 46);
            btnHunt.setLayoutParams(new LinearLayout.LayoutParams(0, dp(46), 1.55f));
            btnHunt.setOnClickListener(v -> {
                if (!hunting) {
                    String t = etCustom.getText().toString().trim();
                    if (!t.isEmpty() && ("CODE9".equals(selectedMode) || seqList.isEmpty())) {
                        loopCnt = 0; seqList.clear(); seqStart = Long.parseLong(t); seqCur = seqStart;
                        seqLen = t.length(); seqEnd = (long) Math.pow(10, seqLen) - 1;
                        if (!"CODE9".equals(selectedMode)) { selectedMode = "CUSTOM"; updatePresetHighlight(); }
                    }
                    mode = selectedMode;
                }
                toggleHunt();
            });
            btnWeb = btn("LIVE SITE", "#1E3A5F", "#38BDF8", 12, 46);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(0, dp(46), 0.75f); wLp.setMargins(dp(4), 0, 0, 0); btnWeb.setLayoutParams(wLp);
            btnWeb.setOnClickListener(v -> {
                webVis = !webVis;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, webVis ? dp(240) : 2);
                lp.setMargins(0, webVis ? dp(4) : 0, 0, 0);
                webHolder.setLayoutParams(lp);
                btnWeb.setText(webVis ? "HIDE" : "LIVE SITE");
            });
            aRow.addView(btnHunt); aRow.addView(btnWeb); ctrl.addView(aRow); root.addView(ctrl);

            webHolder = new LinearLayout(this); webHolder.setOrientation(LinearLayout.VERTICAL);
            webHolder.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
            root.addView(webHolder);

            LinearLayout dRow = row(4, 3);
            btnFromDt = btn("📅 FROM: ALL", "#1E293B", "#38BDF8", 11, 38);
            btnFromDt.setOnClickListener(v -> { fromDate = nextDate(fromDate); btnFromDt.setText("📅 FROM: " + fromDate); refreshUI(); });
            btnToDt = btn("📅 TO: ALL", "#1E293B", "#38BDF8", 11, 38);
            btnToDt.setOnClickListener(v -> { toDate = nextDate(toDate); btnToDt.setText("📅 TO: " + toDate); refreshUI(); });
            dRow.addView(btnFromDt); dRow.addView(btnToDt); root.addView(dRow);

            ScrollView sc = new ScrollView(this);
            LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(-1, 0, 1f); scLp.setMargins(0, 0, 0, dp(4)); sc.setLayoutParams(scLp);
            listContainer = new LinearLayout(this); listContainer.setOrientation(LinearLayout.VERTICAL); sc.addView(listContainer); root.addView(sc);

            LinearLayout bRow = row(0, 0);
            Button bCopy = btn("📲 SEND ALL TO MY WHATSAPP", "#16A34A", "#4ADE80", 12, 46);
            bCopy.setLayoutParams(new LinearLayout.LayoutParams(0, dp
