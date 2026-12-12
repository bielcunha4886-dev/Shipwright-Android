package com.dishii.soh;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.Random;

/** A small instrument panel above SDL. The center button is the only way to start capture. */
final class MicPanel extends LinearLayout implements OcarinaMic.Listener {
    static final int REQUEST = 2297;
    private static final int GOLD = 0xffffd888, CREAM = 0xfffff1cb, MINT = 0xff96f3c4;
    private static final String[] NOTES = {"Dó","Dó♯","Ré","Ré♯","Mi","Fá","Fá♯","Sol","Sol♯","Lá","Lá♯","Si"};
    private static final String[] SONGS = {"Canção de Ninar de Zelda","Canção do Sol","Minueto da Floresta",
            "Réquiem do Espírito","Canção de Epona","Canção do Tempo","Bolero do Fogo","Noturno da Sombra",
            "Canção de Saria","Canção das Tempestades","Serenata da Água","Prelúdio da Luz"};
    private static final float[] GAINS = {.5f, 1f, 2f, 4f};
    private static final String[] SENSITIVITY = {"Baixa","Normal","Alta","Máxima"};
    private final MainActivity owner;
    private final TextView title, status, note, sensitivity;
    private final Button toggle;
    private final Gauge gauge;
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path border = new Path();
    private final Random grain = new Random();
    private OcarinaMic worker;
    private boolean expanded, inGame, resumed, pendingGrant;
    private int setting = 1;
    private long songUntil, noteUntil, testUntil, collapseAt;

    MicPanel(MainActivity activity) {
        super(activity);
        owner = activity;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setWillNotDraw(false);
        setClickable(true);
        setPadding(dp(9),dp(3),dp(9),dp(7));
        setElevation(dp(5));
        title = label("♪  Microfone", 14, GOLD);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        addView(title, -1, dp(36));
        title.setOnClickListener(v -> expand(!expanded));
        LinearLayout row = new LinearLayout(owner);
        row.setGravity(Gravity.CENTER);
        note = label("—", 17, MINT);
        note.setTypeface(Typeface.SERIF, Typeface.BOLD);
        row.addView(note, dp(60), dp(46));
        toggle = new Button(owner);
        toggle.setText("Ativar microfone");
        toggle.setAllCaps(false);
        toggle.setPadding(0,0,0,0);
        toggle.setTextSize(14);
        toggle.setTextColor(CREAM);
        toggle.setTypeface(Typeface.SERIF, Typeface.BOLD);
        toggle.setBackgroundTintList(null);
        toggle.setBackgroundResource(R.drawable.mic_switch);
        toggle.setOnClickListener(v -> {
            if (worker != null) stop("Microfone desligado");
            else requestStart();
        });
        row.addView(toggle, dp(146), dp(46));
        sensitivity = label("", 11, GOLD);
        setting = Math.max(0, Math.min(3, owner.preferences.getInt("micSensitivity", 1)));
        showSensitivity();
        sensitivity.setOnClickListener(v -> {
            setting = (setting + 1) % GAINS.length;
            owner.preferences.edit().putInt("micSensitivity", setting).apply();
            if (worker != null) worker.gain = GAINS[setting];
            showSensitivity();
        });
        row.addView(sensitivity, dp(60), dp(46));
        addView(row, -1, dp(48));
        gauge = new Gauge(owner);
        addView(gauge, dp(245), dp(12));
        status = label("", 13, CREAM);
        addView(status, -1, dp(25));
        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(dp(126), -2);
        params.addRule(RelativeLayout.CENTER_HORIZONTAL);
        params.topMargin = dp(3);
        ((ViewGroup)MainActivity.getContentView()).addView(this, params);
        expand(false);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private TextView label(String value, int size, int color) {
        TextView t = new TextView(owner);
        t.setText(value);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(color);
        t.setShadowLayer(2, 0, 1, Color.BLACK);
        return t;
    }

    private void showSensitivity() {
        sensitivity.setText("Ganho\n" + SENSITIVITY[setting]);
        sensitivity.setContentDescription("Sensibilidade " + SENSITIVITY[setting] + ". Toque para alterar.");
    }

    private void expand(boolean open) {
        if (!open) stop("Microfone desligado");
        collapseAt = 0;
        expanded = open;
        for (int i = 1; i < getChildCount(); ++i) getChildAt(i).setVisibility(open ? VISIBLE : GONE);
        title.setText(open ? "◆   Ocarina   ·   recolher   ◆" : "♪  Microfone");
        title.setContentDescription(open ? "Fechar painel e desligar microfone" : "Abrir painel do microfone");
        ViewGroup.LayoutParams params = getLayoutParams();
        params.width = dp(open ? 286 : 126);
        setLayoutParams(params);
        if (open && worker == null) status.setText(inGame ? "Ative e toque a melodia" : "Teste livre · equipe a ocarina para jogar");
        invalidate();
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!resumed) return;
            boolean playing = OcarinaMic.listening() != 0;
            if (playing != inGame) {
                inGame = playing;
                if (playing) expand(true);
                else {
                    boolean matched = SystemClock.elapsedRealtime() < songUntil && worker != null;
                    stop(matched ? status.getText().toString() : "Microfone desligado");
                    if (matched) collapseAt = songUntil;
                    else expand(false);
                }
            }
            if (collapseAt > 0 && SystemClock.elapsedRealtime() >= collapseAt) expand(false);
            if (!playing && worker != null && SystemClock.elapsedRealtime() >= testUntil)
                stop("Teste encerrado · toque para repetir");
            postDelayed(this, 100);
        }
    };

    void resumePanel() {
        resumed = true;
        removeCallbacks(poll);
        post(poll);
        if (pendingGrant) permissionResult(true);
    }

    void pausePanel() {
        resumed = false;
        removeCallbacks(poll);
        stop("Microfone desligado");
    }

    private void requestStart() {
        if (!resumed || !expanded) return;
        collapseAt = 0;
        if (owner.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            owner.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST);
        } else permissionResult(true);
    }

    void permissionResult(boolean granted) {
        pendingGrant = granted && !resumed;
        if (!granted) { stop("Permita o microfone nas configurações"); return; }
        if (!expanded || !resumed || worker != null) return;
        collapseAt = 0;
        testUntil = SystemClock.elapsedRealtime() + 60000;
        songUntil = noteUntil = 0;
        worker = new OcarinaMic(this, GAINS[setting]);
        status.setText("Conectando…");
        toggle.setSelected(true);
        toggle.setText("Desligar");
        worker.start();
    }

    private void stop(String message) {
        if (worker != null) worker.cancelCapture();
        worker = null;
        toggle.setSelected(false);
        toggle.setText("Ativar microfone");
        note.setText("—");
        gauge.level(0);
        status.setText(message);
    }

    @Override public void update(OcarinaMic source, String message, int peak, int pitch, int song, boolean finished) {
        post(() -> {
            if (worker != source) return;
            if (finished) { stop(message); return; }
            long now = SystemClock.elapsedRealtime();
            gauge.level(peak);
            if (pitch > 0) {
                note.setText(NOTES[pitch % 12] + (pitch / 12 - 1));
                noteUntil = now + 240;
            } else if (now > noteUntil) note.setText("—");
            if (song >= 0 && song < SONGS.length) {
                status.setText("♪ " + SONGS[song]);
                songUntil = now + 2800;
            } else if (now >= songUntil) status.setText(message);
        });
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight(), cut = dp(10);
        border.reset();
        border.moveTo(cut,1); border.lineTo(w-cut,1); border.lineTo(w-1,cut);
        border.lineTo(w-1,h-cut); border.lineTo(w-cut,h-1); border.lineTo(cut,h-1);
        border.lineTo(1,h-cut); border.lineTo(1,cut); border.close();
        c.save();
        c.clipPath(border);
        brush.setStyle(Paint.Style.FILL);
        brush.setShader(new LinearGradient(0,0,0,h,0xff513321,0xff21160f,Shader.TileMode.CLAMP));
        c.drawPath(border,brush);
        brush.setShader(null);
        grain.setSeed(314);
        brush.setStrokeWidth(1);
        for (int i=0; i<110; i++) {
            float y = grain.nextFloat()*h;
            brush.setColor((i%3==0) ? 0x1de59c53 : 0x290e0601);
            c.drawLine(0,y,w,y+grain.nextFloat()*dp(5),brush);
        }
        brush.setColor(0xff132e28);
        c.drawRoundRect(dp(7),dp(6),w-dp(7),h-dp(6),cut,cut,brush);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(dp(1));
        brush.setColor(0xffba8b47);
        c.drawRoundRect(dp(7),dp(6),w-dp(7),h-dp(6),cut,cut,brush);
        c.restore();
        brush.setStrokeWidth(dp(1.5f));
        brush.setColor(GOLD);
        c.drawPath(border,brush);
        brush.setStyle(Paint.Style.FILL);
        for (float x : new float[]{dp(8), w-dp(8)}) {
            c.drawCircle(x,dp(9),dp(2),brush);
            c.drawCircle(x,h-dp(9),dp(2),brush);
        }
    }

    private static final class Gauge extends View {
        private final Paint paint = new Paint();
        private int bars;
        Gauge(MainActivity owner) { super(owner); }
        void level(int peak) {
            bars = Math.max(0, Math.min(30, (int)(30 + 10 * Math.log10(Math.max(1,peak) / 32768.))));
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            float step = getWidth()/30f;
            for (int i=0; i<30; ++i) {
                paint.setColor(i>=bars ? 0xff37534a : i<24 ? MINT : i<29 ? GOLD : 0xffff865c);
                canvas.drawRect(i*step,getHeight()*.3f,(i+.8f)*step,getHeight()*.9f,paint);
            }
        }
    }
}
