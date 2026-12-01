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
            bCopy.setLayoutParams(new LinearLayout.LayoutParams(0, dp(46), 1.65f));
            bCopy.setOnClickListener(v -> {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < nums.size(); i++) if (inRange(i)) sb.append(nums.get(i)).append(" (").append(dts.get(i)).append(")\n");
                if (sb.length() == 0) Toast.makeText(this, "Koi number nahi hai", Toast.LENGTH_SHORT).show();
                else sendToMyWhatsApp("🔥 *BMN Number Finder Results:*\n\n" + sb.toString());
            });
            Button bClr = btn("CLEAR", "#7F1D1D", "#EF4444", 13, 46);
            LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(0, dp(46), 0.55f); clLp.setMargins(dp(4), 0, 0, 0); bClr.setLayoutParams(clLp);
            bClr.setOnClickListener(v -> { nums.clear(); dts.clear(); tgs.clear(); tms.clear(); seen.clear(); scanned = 0; saveData(); refreshUI(); });
            bRow.addView(bCopy); bRow.addView(bClr); root.addView(bRow);
            rootFrame.addView(root);

            registerOverlay = overlay("#FA060D1A");
            registerOverlay.addView(centerTxt("SIM • BMN NUMBER FINDER", "#FF7A1A", 20));
            registerOverlay.addView(centerTxt("\nApna Naam aur Apna WhatsApp Number Likhein\n(Har naya number isi WhatsApp par aayega)\nDevice ID: " + devId + "\n", "#F5D06F", 13));
            etName = inp("Apna Poora Naam Likhein", "#94A3B8", "#12233E", "#FF6B00", 46); registerOverlay.addView(etName);
            etPhone = inp("Apna WhatsApp Number (03...)", "#94A3B8", "#12233E", "#FF6B00", 46); etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
            LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(-1, dp(46)); phLp.setMargins(0, dp(8), 0, dp(14)); etPhone.setLayoutParams(phLp); registerOverlay.addView(etPhone);
            Button bReg = btn("▶ START 7-DAY FREE TRIAL", "#16A34A", "#4ADE80", 15, 50); bReg.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(50)));
            bReg.setOnClickListener(v -> {
                uName = etName.getText().toString().trim(); uPhone = etPhone.getText().toString().trim();
                if (uName.isEmpty() || uPhone.length() < 10) { Toast.makeText(this, "Sahi Naam aur Number likhein!", Toast.LENGTH_SHORT).show(); return; }
                getSharedPreferences("HBMN", MODE_PRIVATE).edit().putString("n", uName).putString("p", uPhone).apply();
                tvNotice.setText("My WhatsApp: " + uPhone + " • Classic Offer");
                registerOverlay.setVisibility(View.GONE); checkLock();
            });
            registerOverlay.addView(bReg); registerOverlay.setVisibility(uName.isEmpty() ? View.VISIBLE : View.GONE);
            rootFrame.addView(registerOverlay);

            lockOverlay = overlay("#FA050A14"); lockOverlay.setVisibility(View.GONE);
            tvLockTitle = centerTxt("⛔ FREE TRIAL KHATAM HO GAYA HAI", "#EF4444", 19);
            tvLockMsg = centerTxt("\nMahana (30 Din) Activation ke liye WhatsApp karein\nDevice ID: " + devId + "\n", "#FFFFFF", 14);
            btnWaLock = btn("💬 WHATSAPP ADMIN", "#16A34A", "#4ADE80", 13, 52); btnWaLock.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(52)));
            btnWaLock.setOnClickListener(v -> openWA("Assalam-o-Alaikum! Mera Free Trial khatam ho gaya hai, meri ID 30 din ke liye chalu kar dein."));
            Button bCid = btn("📋 COPY MY ID (" + devId + ")", "#1E3A5F", "#38BDF8", 13, 46);
            LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(-1, dp(46)); ciLp.setMargins(0, dp(10), 0, 0); bCid.setLayoutParams(ciLp);
            bCid.setOnClickListener(v -> copyTxt(devId, "ID Copied: " + devId));
            lockOverlay.addView(tvLockTitle); lockOverlay.addView(tvLockMsg); lockOverlay.addView(btnWaLock); lockOverlay.addView(bCid);
            rootFrame.addView(lockOverlay);

            setContentView(rootFrame); loadData(); refreshUI(); checkLock();
            initWeb();
            h.postDelayed(syncTask, 1500);
        } catch (Throwable t) {
            TextView e = txt("Error: " + t, "#FFFFFF", 14); e.setBackgroundColor(Color.RED); e.setPadding(30, 60, 30, 30); setContentView(e);
        }
    }

    private String formatMyWaPhone() {
        String p = uPhone.replaceAll("[^0-9]", "");
        if (p.startsWith("03") && p.length() == 11) return "92" + p.substring(1);
        if (p.startsWith("923") && p.length() == 12) return p;
        return p;
    }

    private void sendToMyWhatsApp(String textMsg) {
        try {
            String targetWa = formatMyWaPhone();
            if (targetWa.isEmpty()) {
                Toast.makeText(this, "Pehle apna WhatsApp number darj karein!", Toast.LENGTH_SHORT).show();
                return;
            }
            copyTxt(textMsg, "Opening Your WhatsApp (" + uPhone + ")...");
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=" + targetWa + "&text=" + URLEncoder.encode(textMsg, "UTF-8")));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable e) {
            copyTxt(textMsg, "WhatsApp nahi khula — Number copy ho gaya hai!");
        }
    }

    private void notifyNewNumber(String num, String tag) {
        try {
            String targetWa = formatMyWaPhone();
            if (targetWa.isEmpty()) return;
            String chId = "bmn_found_alert";
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null) {
                NotificationChannel ch = new NotificationChannel(chId, "New Golden Number Alert", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            String waText = "✅ *New Golden Number:*\n*" + num + "*\n(" + tag + ")";
            Intent waIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=" + targetWa + "&text=" + URLEncoder.encode(waText, "UTF-8")));
            PendingIntent pi = PendingIntent.getActivity(this, (int) (System.currentTimeMillis() % 10000), waIntent, PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, chId) : new Notification.Builder(this);
            Notification n = nb.setContentTitle("🔥 MIL GAYA: " + num)
                .setContentText(tag + " • Tap karke apne WhatsApp (" + uPhone + ") par bhejein")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setAutoCancel(true).setContentIntent(pi).build();
            if (nm != null) nm.notify((int) (System.currentTimeMillis() % 90000), n);
        } catch (Throwable ignored) {}
    }

    @Override protected void onPause() {
        super.onPause();
        if (hunting && webView != null) { webView.onResume(); webView.resumeTimers(); }
    }

    private void setBgMode(boolean active) {
        try {
            Intent svc = new Intent(this, HuntBgService.class);
            if (active) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null && wakeLock == null) { wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BMNFinder:HuntLock"); wakeLock.acquire(); }
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc); else startService(svc);
            } else {
                if (wakeLock != null && wakeLock.isHeld()) { wakeLock.release(); wakeLock = null; }
                stopService(svc);
            }
        } catch (Throwable ignored) {}
    }

    public static class HuntBgService extends Service {
        @Override public int onStartCommand(Intent intent, int flags, int startId) {
            String chId = "bmn_finder_bg";
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(chId, "BMN Hunting", NotificationManager.IMPORTANCE_LOW);
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.createNotificationChannel(ch);
            }
            PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, chId) : new Notification.Builder(this);
            Notification n = nb.setContentTitle("BMN Number Finder Active")
                .setContentText("Background mein Golden Numbers hunt ho rahe hain...")
                .setSmallIcon(android.R.drawable.ic_popup_sync)
                .setContentIntent(pi).setOngoing(true).build();
            if (Build.VERSION.SDK_INT >= 29) startForeground(786, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(786, n);
            return START_STICKY;
        }
        @Override public IBinder onBind(Intent intent) { return null; }
    }

    private void buildPresetButtons() {
        presetContainer.removeAllViews();
        presetBtns.clear(); presetKeys.clear(); presetLabels.clear();
        String[][] btns = {
            {"0330-0337 + 9", "CODE9"},
            {"010101 -> 989898", "ABABAB"},
            {"1110101 -> 9999898", "XXXABAB"},
            {"0101001 -> 9898998", "ABABXAB"},
            {"0100101 -> 9899898", "ABXABAB"},
            {"0101000 -> 9898999", "ABABXXX"},
            {"111222 -> 999888", "AAABBB"},
            {"112233 -> 998877", "AABBCC"},
            {"00001 -> 99998", "TETRA"},
            {"12345 -> 56789", "LADDER"},
            {"786 + GOLDEN", "VIP786"},
            {"000 -> 999 TRIPLE", "TRIPLE"}
        };
        LinearLayout r1 = row(0, 3);
        LinearLayout r2 = row(0, 2);
        presetContainer.addView(r1);
        presetContainer.addView(r2);
        for (int i = 0; i < btns.length; i++) {
            final String lbl = btns[i][0];
            final String mKey = btns[i][1];
            Button b = new Button(this);
            b.setText("⚡ " + lbl);
            b.setTextColor(Color.WHITE);
            b.setTextSize(11);
            b.setTypeface(null, Typeface.BOLD);
            b.setPadding(dp(10), 0, dp(10), 0);
            b.setBackground(pressBox("#1A2942", "#D4AF37", 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(40));
            lp.setMargins(dp(2), 0, dp(3), 0);
            b.setLayoutParams(lp);
            addPressAnim(b);
            presetBtns.add(b); presetKeys.add(mKey); presetLabels.add(lbl);
            b.setOnClickListener(v -> {
                if (hunting) toggleHunt();
                if ("CODE9".equals(mKey)) showCode9Dialog();
                else selectGoldenMode(mKey, lbl);
            });
            if (i < 6) r1.addView(b); else r2.addView(b);
        }
        updatePresetHighlight();
    }

    private void updatePresetHighlight() {
        for (int i = 0; i < presetBtns.size(); i++) {
            Button b = presetBtns.get(i);
            String k = presetKeys.get(i);
            String lbl = presetLabels.get(i);
            boolean isSel = k.equals(selectedMode);
            b.setText(isSel ? ("✅ " + lbl) : ("⚡ " + lbl));
            b.setTextColor(isSel ? Color.BLACK : Color.WHITE);
            b.setBackground(pressBox(isSel ? "#F59E0B" : "#1A2942", isSel ? "#FEF08A" : "#D4AF37", 8));
        }
    }

    private void showCode9Dialog() {
        if (locked) return;
        EditText input = new EditText(this);
        input.setHint("1 se 7 hindse likhein (e.g. 2324)");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        input.setTextSize(16);
        input.setTypeface(null, Typeface.BOLD);
        String cur = etCustom.getText().toString().trim();
        if (!cur.isEmpty() && cur.length() <= 7) input.setText(cur);

        new AlertDialog.Builder(this)
            .setTitle("⚡ 0330-0337 + 9 Strict Series")
            .setMessage("Apne digits likhein (e.g. 2324). Select karne ke baad jab aap START AUTO HUNT dabayenge tabhi shuru hoga!")
            .setView(input)
            .setPositiveButton("✅ SELECT SERIES", (d, w) -> {
                String val = input.getText().toString().trim();
                if (val.isEmpty() || val.length() > 7) {
                    Toast.makeText(this, "Meharbani karke 1 se 7 hindse likhein!", Toast.LENGTH_SHORT).show();
                    return;
                }
                selectedMode = "CODE9"; mode = "CODE9"; loopCnt = 0; listIdx = 0; seqList.clear();
                seqStart = Long.parseLong(val);
                seqCur = seqStart;
                seqLen = val.length();
                seqEnd = (long) Math.pow(10, seqLen) - 1;
                etCustom.setText(val);
                updatePresetHighlight();
                tvLive.setText("✅ Selected: 0330-0337 + 9 (" + val + ") — Ab ▶ START AUTO HUNT Dabaye");
            })
            .setNegativeButton("CANCEL", null)
            .show();
    }

    private void selectGoldenMode(String mKey, String lbl) {
        selectedMode = mKey; mode = mKey; loopCnt = 0; listIdx = 0; seqList.clear();
        if ("ABABAB".equals(mKey)) {
            for (int a = 1; a <= 98; a++) { String s = pad2(a); seqList.add(s + s + s); }
        } else if ("XXXABAB".equals(mKey)) {
            for (int x = 1; x <= 9; x++) for (int a = 1; a <= 98; a++) { String s = pad2(a); seqList.add("" + x + x + x + s + s); }
        } else if ("ABABXAB".equals(mKey)) {
            for (int a = 1; a <= 98; a++) { String s = pad2(a); for (int x = 0; x <= 9; x++) seqList.add(s + s + x + s); }
        } else if ("ABXABAB".equals(mKey)) {
            for (int a = 1; a <= 98; a++) { String s = pad2(a); for (int x = 0; x <= 9; x++) seqList.add(s + x + s + s); }
        } else if ("ABABXXX".equals(mKey)) {
            for (int a = 1; a <= 98; a++) { String s = pad2(a); for (int x = 0; x <= 9; x++) seqList.add(s + s + x + x + x); }
        } else if ("AAABBB".equals(mKey)) {
            for (int a = 1; a <= 9; a++) for (int b = 0; b <= 9; b++) if (a != b) seqList.add("" + a + a + a + b + b + b);
        } else if ("AABBCC".equals(mKey)) {
            for (int a = 1; a <= 9; a++) for (int b = 0; b <= 9; b++) for (int c = 0; c <= 9; c++) seqList.add("" + a + a + b + b + c + c);
        } else if ("TETRA".equals(mKey)) {
            for (int x = 0; x <= 9; x++) for (int a = 0; a <= 9; a++) if (x != a) { seqList.add("" + x + x + x + x + a); seqList.add("" + a + x + x + x + x); }
        } else if ("LADDER".equals(mKey)) {
            String[] ld = {"01234", "12345", "23456", "34567", "45678", "56789", "98765", "87654", "76543", "65432", "54321", "012345", "123456", "234567", "345678", "456789"};
            Collections.addAll(seqList, ld);
        } else if ("VIP786".equals(mKey)) {
            String[] v7 = {"786786", "786000", "786111", "786222", "786333", "786444", "786555", "786666", "786777", "786888", "786999", "000786", "111786", "777786", "888786", "999786"};
            Collections.addAll(seqList, v7);
        } else if ("TRIPLE".equals(mKey)) {
            for (int x = 0; x <= 9; x++) seqList.add("" + x + x + x);
        }
        if (!seqList.isEmpty()) etCustom.setText(seqList.get(0));
        updatePresetHighlight();
        tvLive.setText("✅ Selected: " + lbl + " — Ab ▶ START AUTO HUNT Dabaye");
    }

    private String nextPattern() {
        if (!seqList.isEmpty()) {
            if (listIdx >= seqList.size()) listIdx = 0;
            return seqList.get(listIdx++);
        }
        if (seqCur > seqEnd) seqCur = seqStart;
        String q = String.format(Locale.US, "%0" + seqLen + "d", seqCur);
        seqCur++;
        return q;
    }

    private String pad2(int v) { return v < 10 ? ("0" + v) : String.valueOf(v); }

    @SuppressLint("SetJavaScriptEnabled") private void initWeb() {
        try {
            webView = new WebView(this);
            WebSettings ws = webView.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            ws.setUserAgentString("Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
            webView.addJavascriptInterface(new Object() {
                @JavascriptInterface public void nativeTap(float x, float y) {
                    h.post(() -> {
                        try {
                            if (webView == null || x <= 0 || y <= 0) return;
                            float sc = webView.getScale();
                            float px = x * sc;
                            float py = y * sc;
                            long now = SystemClock.uptimeMillis();
                            MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, px, py, 0);
                            MotionEvent up = MotionEvent.obtain(now + 40, now + 40, MotionEvent.ACTION_UP, px, py, 0);
                            webView.dispatchTouchEvent(down);
                            webView.dispatchTouchEvent(up);
                            down.recycle();
                            up.recycle();
                        } catch (Throwable ignored) {}
                    });
                }
                @JavascriptInterface public void onFound(String j, String q, boolean isManual) {
                    h.post(() -> {
                        busySearch = false;
                        try {
                            if (!q.equals(activeSearchQ)) return;
                            JSONArray a = new JSONArray(j);
                            long now = System.currentTimeMillis();
                            String td = new SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(new Date(now));
                            boolean added = false, hitManual = false;
                            StringBuilder freshBatch = new StringBuilder();
                            for (int i = 0; i < a.length(); i++) {
                                String n = a.getString(i).replaceAll("[^0-9]", "");
                                if (n.length() != 11) continue;
                                scanned++;
                                boolean okPfx = n.startsWith("033") && n.charAt(3) >= '0' && n.charAt(3) <= '7';
                                boolean match = false;
                                if (isManual) {
                                    match = okPfx && n.contains(q);
                                    if (match) hitManual = true;
                                } else if ("CODE9".equals(mode)) {
                                    match = okPfx && n.charAt(4) == '9' && (q.isEmpty() || n.substring(4).contains(q));
                                } else {
                                    match = okPfx && (q.isEmpty() || n.contains(q));
                                }
                                if (match) {
                                    String tag = isManual ? ("Manual: " + q) : ("CODE9".equals(mode) ? n.substring(0, 4) + "-9 + " + q : (selectedMode + ": " + q));
                                    if (!seen.contains(n)) {
                                        seen.add(n); nums.add(n); dts.add(td); tms.add(now); tgs.add(tag);
                                        added = true;
                                        freshBatch.append("*").append(n).append("* (").append(tag).append(")\n");
                                        notifyNewNumber(n, tag);
                                    } else if (isManual) {
                                        freshBatch.append("*").append(n).append("* (").append(tag).append(")\n");
                                    }
                                }
                            }
                            if (isManual) {
                                btnSearchMan.setText("🔍 MANUAL FINDER");
                                tvLive.setText(hitManual ? "✅ MIL GAYA: \"" + q + "\" Desktop & WhatsApp Par Bhej Diya!" : "❌ \"" + q + "\" Available Nahi — Naya Likhein");
                            }
                            if (added) saveData();
                            refreshUI();
                            if ((added || isManual) && autoWa && freshBatch.length() > 0) {
                                sendToMyWhatsApp("🔥 *Golden Number Found (" + q + "):*\n\n" + freshBatch.toString());
                            }
                        } catch (Throwable ignored) {}
                    });
                }
            }, "BMNHunter");
            webView.setWebChromeClient(new WebChromeClient());
            webView.setWebViewClient(new WebViewClient() {
                @Override public void onReceivedSslError(WebView v, SslErrorHandler handler, SslError err) { handler.proceed(); }
                @Override public void onPageFinished(WebView v, String u) {
                    pageReady = true;
                    tvLive.setText("✅ Classic Offer Ready — Series Select Karke START AUTO HUNT Dabaye");
                    webView.evaluateJavascript("document.querySelectorAll('div,button,span,a,label').forEach(e=>{var t=(e.innerText||'').trim();if(t.indexOf('" + offer + "')===0||t==='Anywhere')e.click();});", null);
                }
            });
            webView.setLayoutParams(new LinearLayout.LayoutParams(-1, -1));
            webHolder.addView(webView);
            webView.loadUrl(BMN_URL);
        } catch (Throwable ignored) {}
    }

    private void scrapeJS(String q, boolean isManual) {
        if (webView == null) return;
        busySearch = true;
        activeSearchQ = q;
        String js = "(function(){"
            + "function fireRealClick(el){"
            + "  if(!el)return;"
            + "  var target=el.closest('button,a,input[type=submit],input[type=button]')||el;"
            + "  ['pointerdown','mousedown','mouseup','click'].forEach(function(ev){"
            + "    try{target.dispatchEvent(new MouseEvent(ev,{bubbles:true,cancelable:true,view:window}));}catch(e){}"
            + "  });"
            + "  try{target.click();}catch(e){}"
            + "  var r=target.getBoundingClientRect();"
            + "  if(r&&r.width>0&&r.height>0){BMNHunter.nativeTap(r.left+r.width/2,r.top+r.height/2);}"
            + "}"
            + "function readResults(){"
            + "  var out=[];"
            + "  var rx=/033\\d{8}/g;"
            + "  var fullTxt=(document.body?document.body.innerText:'');"
            + "  var cut=fullTxt.indexOf('Choose from below Special Numbers');"
            + "  var topTxt=(cut>0)?fullTxt.substring(0,cut):fullTxt;"
            + "  var m=topTxt.match(rx)||[];"
            + "  for(var x=0;x<m.length;x++)if(out.indexOf(m[x])===-1)out.push(m[x]);"
            + "  return out;"
            + "}"
            + "var oldStr=readResults().join(',');"
            + "document.querySelectorAll('div,button,span,a,label').forEach(function(e){var t=(e.innerText||'').trim();if(t.indexOf('" + offer + "')===0)try{e.click();}catch(x){}});"
            + "var bestInp=document.querySelector('input[placeholder*=\"4-7\"],input[placeholder*=\"Digits\"],input[placeholder*=\"digits\"]');"
            + "var searchBtn=null;"
            + "document.querySelectorAll('button,a,span,div,input[type=submit],input[type=button]').forEach(function(b){"
            + "  var tx=(b.innerText||b.value||'').trim();"
            + "  if(tx==='Search')searchBtn=b;"
            + "});"
            + "if(!bestInp&&searchBtn&&searchBtn.parentElement){"
            + "  bestInp=searchBtn.parentElement.querySelector('input');"
            + "  if(!bestInp&&searchBtn.parentElement.parentElement)bestInp=searchBtn.parentElement.parentElement.querySelector('input');"
            + "}"
            + "if(bestInp){"
            + "  bestInp.scrollIntoView({block:'center'});"
            + "  bestInp.focus();"
            + "  bestInp.click();"
            + "  var setter=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
            + "  if(setter)setter.call(bestInp,'" + q + "');else bestInp.value='" + q + "';"
            + "  bestInp.setAttribute('value','" + q + "');"
            + "  bestInp.dispatchEvent(new Event('input',{bubbles:true}));"
            + "  bestInp.dispatchEvent(new Event('change',{bubbles:true}));"
            + "  bestInp.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',keyCode:13,which:13,bubbles:true}));"
            + "  bestInp.dispatchEvent(new KeyboardEvent('keyup',{key:'Enter',keyCode:13,which:13,bubbles:true}));"
            + "  if(window.jQuery)try{window.jQuery(bestInp).val('" + q + "').trigger('input').trigger('change');}catch(x){}"
            + "}"
            + "setTimeout(function(){fireRealClick(searchBtn);},250);"
            + "setTimeout(function(){"
            + "  var m=readResults();"
            + "  if(m.join(',')===oldStr&&'" + q + "'!==''){"
            + "    fireRealClick(searchBtn);"
            + "    setTimeout(function(){BMNHunter.onFound(JSON.stringify(readResults()),'" + q + "'," + isManual + ");},2000);"
            + "  }else{"
            + "    BMNHunter.onFound(JSON.stringify(m),'" + q + "'," + isManual + ");"
            + "  }"
            + "},3200);"
            + "})();";
        webView.evaluateJavascript(js, null);
    }

    private String nextDate(String cur) {
        ArrayList<String> ud = new ArrayList<>(); ud.add("ALL");
        for (String d : dts) if (!ud.contains(d)) ud.add(d);
        return ud.get((ud.indexOf(cur) + 1) % ud.size());
    }

    private boolean inRange(int idx) {
        String d = dts.get(idx);
        if (!"ALL".equals(fromDate) && "ALL".equals(toDate)) return d.equals(fromDate);
        if ("ALL".equals(fromDate) && !"ALL".equals(toDate)) return d.equals(toDate);
        if (!"ALL".equals(fromDate) && !"ALL".equals(toDate)) {
            int iFrom = dts.indexOf(fromDate), iTo = dts.lastIndexOf(toDate);
            if (iFrom > iTo) { int tmp = iFrom; iFrom = iTo; iTo = tmp; }
            return idx >= iFrom && idx <= iTo;
        }
        return true;
    }

    private void syncConfig() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(CFG_URL + "?t=" + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(5000); BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder(); String l; while ((l = br.readLine()) != null) sb.append(l); br.close();
                JSONObject cfg = new JSONObject(sb.toString());
                String st = cfg.optString("status", "ON").toUpperCase();
                waAdmin = cfg.optString("whatsapp", "923359005000"); trialDays = cfg.optInt("trial_days", 7);
                offer = cfg.optString("offer", "Classic Offer");
                JSONObject uObj = cfg.optJSONObject("users"); paidDays = uObj != null ? uObj.optInt(devId, 0) : 0;
                String nt = cfg.optString("notice", "");
                h.post(() -> {
                    if (!nt.isEmpty() && uPhone.isEmpty()) tvNotice.setText(nt);
                    if ("OFF".equals(st)) { locked = true; if (hunting) toggleHunt(); tvLockTitle.setText("⛔ APP LOCKED BY ADMIN"); lockOverlay.setVisibility(View.VISIBLE); }
                    else checkLock();
                });
            } catch (Throwable ignored) {}
        }).start();
    }

    @SuppressLint("HardwareIds") private void initDevice() {
        String id = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        devId = "HDY-" + (Math.abs((id == null ? "PK99" : id).hashCode()) % 9000 + 1000);
        SharedPreferences sp = getSharedPreferences("HBMN", MODE_PRIVATE);
        uName = sp.getString("n", ""); uPhone = sp.getString("p", "");
        if (sp.getLong("ms", 0L) == 0L) sp.edit().putLong("ms", System.currentTimeMillis()).apply();
    }

    private String remLabel() {
        if (paidDays > 0) return "VIP (" + paidDays + " Days)";
        long left = Math.max(0, trialDays - (System.currentTimeMillis() - getSharedPreferences("HBMN", MODE_PRIVATE).getLong("ms", System.currentTimeMillis())) / 86400000L);
        return left > 0 ? ("TRIAL: " + left + " Days Left") : "EXPIRED";
    }

    private void checkLock() {
        tvDev.setText("ID: " + devId + " | " + remLabel());
        long el = (System.currentTimeMillis() - getSharedPreferences("HBMN", MODE_PRIVATE).getLong("ms", System.currentTimeMillis())) / 86400000L;
        if (paidDays <= 0 && el >= trialDays) {
            locked = true; if (hunting) toggleHunt();
            tvLockTitle.setText("⛔ " + trialDays + "-DAY FREE TRIAL KHATAM");
            tvLockMsg.setText("\nNaam: " + uName + "\nDevice ID: " + devId + "\n\n30 Din package ke liye WhatsApp karein:\n");
            lockOverlay.setVisibility(View.VISIBLE); tvStatus.setText("● EXPIRED"); tvStatus.setTextColor(Color.RED);
        } else {
            locked = false; lockOverlay.setVisibility(View.GONE);
            tvStatus.setText(hunting ? "● BG HUNTING" : (paidDays > 0 ? "● VIP" : "● TRIAL")); tvStatus.setTextColor(Color.parseColor("#4ADE80"));
        }
    }

    private void toggleHunt() {
        if (locked) return;
        hunting = !hunting;
        busySearch = false;
        btnHunt.setText(hunting ? "⏹ STOP HUNTING" : "▶ START AUTO HUNT");
        btnHunt.setBackground(pressBox(hunting ? "#DC2626" : "#16A34A", hunting ? "#FCA5A5" : "#4ADE80", 10));
        setBgMode(hunting);
        checkLock(); h.removeCallbacks(huntTask); if (hunting) h.post(huntTask);
    }

    private void refreshUI() {
        tvStats.setText("Scanned: " + scanned + "  |  Saved: " + nums.size()); listContainer.removeAllViews(); int c = 0;
        for (int i = nums.size() - 1; i >= 0; i--) {
            if (!inRange(i)) continue; c++;
            final String n = nums.get(i), d = dts.get(i), t = tgs.get(i);
            LinearLayout r = row(0, 3); r.setGravity(Gravity.CENTER_VERTICAL); r.setBackground(pressBox("#13233D", "#334155", 8)); r.setPadding(dp(8), dp(6), dp(8), dp(6));
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            col.addView(txt(c + ".  " + n, "#FFFFFF", 16)); col.addView(txt(d + "  •  " + t, "#CBD5E1", 11));
            TextView cp = txt("WA SEND", "#4ADE80", 11); cp.setBackground(pressBox("#064E3B", "#10B981", 8)); cp.setPadding(dp(10), dp(6), dp(10), dp(6));
            r.addView(col); r.addView(cp); addPressAnim(r);
            r.setOnClickListener(v -> sendToMyWhatsApp("✅ *Golden Number:* " + n + " (" + t + ")"));
            listContainer.addView(r);
        }
    }

    private void saveData() {
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < nums.size(); i++) a.put(new JSONObject().put("n", nums.get(i)).put("d", dts.get(i)).put("t", tgs.get(i)).put("m", tms.get(i)));
            String raw = a.toString();
            getSharedPreferences("HBMN", MODE_PRIVATE).edit().putString("data", raw).apply();
            File ext = getExternalFilesDir(null);
            if (ext != null) { FileOutputStream fos = new FileOutputStream(new File(ext, "BMN_Permanent.json")); fos.write(raw.getBytes("UTF-8")); fos.close(); }
        } catch (Throwable ignored) {}
    }

    private void loadData() {
        try {
            String raw = getSharedPreferences("HBMN", MODE_PRIVATE).getString("data", "");
            if (raw.isEmpty() || "[]".equals(raw)) {
                File ext = getExternalFilesDir(null);
                if (ext != null) { File f = new File(ext, "BMN_Permanent.json"); if (f.exists()) { FileInputStream fis = new FileInputStream(f); byte[] b = new byte[(int) f.length()]; fis.read(b); fis.close(); raw = new String(b, "UTF-8"); } }
            }
            if (!raw.isEmpty()) {
                JSONArray a = new JSONArray(raw);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i); String n = o.getString("n");
                    if (!seen.contains(n)) { seen.add(n); nums.add(n); dts.add(o.optString("d", "Saved")); tgs.add(o.optString("t", "BMN")); tms.add(o.optLong("m", System.currentTimeMillis())); }
                }
            }
        } catch (Throwable ignored) {}
    }

    private void openWA(String m) {
        try {
            String full = m + "\n\n*Naam:* " + uName + "\n*Mobile:* " + uPhone + "\n*Device ID:* " + devId;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=" + waAdmin + "&text=" + URLEncoder.encode(full, "UTF-8"))));
        } catch (Throwable e) { copyTxt(devId, "ID Copied: " + devId); }
    }

    private void copyTxt(String t, String m) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("BMN", t)); Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
    }

    @SuppressLint("ClickableViewAccessibility") private void addPressAnim(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                view.animate().scaleX(0.90f).scaleY(0.90f).alpha(0.65f).setDuration(60).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(90).start();
            }
            return false;
        });
    }

    private LinearLayout col(String bg, int p) { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setBackgroundColor(Color.parseColor(bg)); l.setPadding(dp(p), dp(p), dp(p), dp(p)); return l; }
    private LinearLayout overlay(String bg) { LinearLayout l = col(bg, 20); l.setGravity(Gravity.CENTER); l.setClickable(true); return l; }
    private LinearLayout row(int t, int b) { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, dp(t), 0, dp(b)); l.setLayoutParams(lp); return l; }
    private TextView txt(String s, String c, int sz) { TextView t = new TextView(this); t.setText(s); t.setTextColor(Color.parseColor(c)); t.setTextSize(sz); t.setTypeface(null, Typeface.BOLD); return t; }
    private TextView centerTxt(String s, String c, int sz) { TextView t = txt(s, c, sz); t.setGravity(Gravity.CENTER); return t; }
    private EditText inp(String h, String hc, String bg, String st, int ht) { EditText e = new EditText(this); e.setHint(h); e.setHintTextColor(Color.parseColor(hc)); e.setTextColor(Color.WHITE); e.setTextSize(13); e.setTypeface(null, Typeface.BOLD); e.setBackground(box(bg, st, 7)); e.setPadding(dp(8), dp(6), dp(8), dp(6)); e.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(ht))); return e; }
    private Button btn(String s, String bg, String st, int sz, int ht) {
        Button b = new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setTextSize(sz); b.setTypeface(null, Typeface.BOLD); b.setPadding(dp(4), 0, dp(4), 0);
        b.setBackground(pressBox(bg, st, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(ht), 1f); lp.setMargins(dp(2), 0, dp(2), 0); b.setLayoutParams(lp);
        addPressAnim(b);
        return b;
    }
    private GradientDrawable box(String bg, String st, int r) { GradientDrawable g = new GradientDrawable(); g.setColor(Color.parseColor(bg)); g.setStroke(dp(1), Color.parseColor(st)); g.setCornerRadius(dp(r)); return g; }
    private Drawable pressBox(String bg, String st, int r) {
        GradientDrawable base = box(bg, st, r);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#88FFFFFF")), base, base);
        }
        return base;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    @Override protected void onDestroy() { h.removeCallbacks(huntTask); h.removeCallbacks(syncTask); setBgMode(false); super.onDestroy(); }
}
