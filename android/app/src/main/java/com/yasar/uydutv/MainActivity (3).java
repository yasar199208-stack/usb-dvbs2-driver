package com.yasar.uydutv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.media.audiofx.DynamicsProcessing;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.util.Rational;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.TransferListener;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DataSource;
import androidx.media3.common.Tracks;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Format;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Calendar;
import java.util.Date;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    static {
        System.loadLibrary("uydutv");
    }

    private static native String openTuner(int fd, int vid, int pid, String directory);
    private static native boolean tune(int frequency, int symbolRate, boolean horizontal);
    private static native byte[] scan(int seconds);
    private static native void setChannel(int service, int pmt, int video, int audio);
    private static native int verticalCount();
    private static native byte[] getStatus();
    private static native byte[] readTkgs(int seconds);
    private static native int readSignal();
    private static native byte[] findServices(int seconds);
    private static native void setVertical(int method);

    private static final String ACTION_USB = "com.yasar.uydutv.USB_PERMISSION";
    private static final int VENDOR_ID = 0x048D;
    private static final int PRODUCT_ID = 0xF036;

    // Aramanin basladigi frekans (ATV, yatay)
    private static final int START_FREQUENCY = 12207;
    private static final int START_SYMBOL_RATE = 27500;

    // Dikey / yatay testi: TRT paketi (dikey) ve ATV paketi (yatay)
    private static final int TRT_FREQUENCY = 12226;
    private static final int TRT_SYMBOL_RATE = 27500;
    private static final int TRT_VIDEO = 2300;
    private static final int ATV_VIDEO = 3050;

    // Frekans listesinin ilk hali; menuden eklenip silinebilir
    // {frekans, sembol orani}, hepsi yatay (H)
    private static final int[][] EXTRA_TRANSPONDERS = {
            {11747, 27500}, {11853, 25000}, {12015, 27500}, {12092, 27500},
            {12245, 27500}, {12379, 30000}, {12423, 30000}, {12458, 27500},
            {12600, 27500}
    };

    // Haritalarda dikey frekanslar bu sayi eklenerek tutulur
    private static final int VERTICAL = 100000;
    private static final int[][] VERTICAL_TRANSPONDERS = {
            {12380, 27500}, {11225, 30000}, {11265, 30000}, {11305, 30000},
            {11345, 29750}, {11385, 30000}, {11425, 30000}, {11727, 27500},
            {11767, 15000}, {11794, 30000}, {11825, 4444}, {11833, 7500},
            {11845, 10833}, {11862, 16666}, {11887, 10833}, {11901, 12500},
            {11958, 27500}, {11996, 27500}, {12034, 27500}, {12111, 27500},
            {12149, 27500}, {12226, 27500}, {12265, 27500}, {12303, 27500},
            {12345, 30000}, {12423, 27500}, {12458, 30000}, {12554, 22500},
            {12578, 4800}
    };

    private static final int REQUEST_BACKUP = 1;
    private static final int REQUEST_RESTORE = 2;
    private static final int REQUEST_LOGOS = 90;
    private static final int REQUEST_LOGO = 3;
    private static final int REQUEST_RECORD = 4;
    private static final int REQUEST_VOICE = 5;
    private static final int REQUEST_TIMED = 6;
    // Duraklatilan yayin en fazla bu kadar biriktirilir
    private static final long SHIFT_LIMIT = 2L * 1024 * 1024 * 1024;
    private static final int REQUEST_OLD_RECORD = 91;
    // Surucu yayini bu kapidan da verir; kayit buradan alinir
    private static final int RECORD_PORT = 5561;
    private static final long WEEK = 7L * 24 * 60 * 60 * 1000;
    // Haftalik kontrolden sonra son kanal yeniden acilir
    private boolean resumeAfterTkgs;
    // Turksat'in kanal listesini yayinladigi frekanslar: frekans, sembol, yatay mi
    private static final int[][] TKGS_TRANSPONDERS = {
            {12380, 27500, 0}, {12423, 27500, 0}, {12423, 30000, 1}, {12458, 30000, 0}
    };
    // Yedek dosyasinda dikey ayarini tutan satir
    private static final String VERTICAL_LINE = "#dikey=";
    private static final String FAVORITE_LINE = "#fav=";
    private static final String ALL = "Tümü";
    private static final String COPIES = "Aynı kanallar";
    private static final String FAVORITES = "★ Favoriler";
    private static final String DEAD = "⚠ Çalışmayan";
    private static final String RADIO = "📻 Radyo";
    private static final String RECENT = "🕘 Son izlenen";
    private static final String CODED = "🔒 Şifreli";
    private static final String OTHER = "Diğer";
    // Kategori adi ve o kategorideki kanallarin sade adlari
    private static final String[][] CATEGORIES = {
            {"Ulusal", ",TRT1,ATV,KANALD,SHOW,STAR,NOW,TV8,KANAL7,BEYAZ,2,TRT2,TV85,A2,TV4,360,"
                    + "TGRT,DREAMTURK,EUROD,SHOWMAX,SHOWTURK,TV8INT,ATVAVRUPA,KANAL7AVRUPA,DANADOLU,"
                    + "TRTTURK,TRTAVAZ,"},
            {"Haber", ",TRTHABER,CNNTURK,NTV,AHABER,HABERTURK,HABERGLOBAL,TGRTHABER,SOZCUSZC,HALK,"
                    + "100,TVNET,24,ULKE,KRT,AKIT,FLASHHABER,LIDERHABER,THTURKHABER,TELENEWS,GZT,"
                    + "BENGUTURK,BLOOMBERGHT,EKOTURK,APARA,CNBCE,EKOL,ANEWS,TRTWORLD,ULUSAL1,BIR,"
                    + ""},
            {"Spor", ",TRTSPOR,TRTSPORYILDIZ,TRT3SPOR,ASPOR,HTSPOR,BEINSPORTSHABER,FB,TIVIBUSPOR,"
                    + "TIVIBUSPOR1,TIVIBUSPOR2,TIVIBUSPOR3,TIVIBUSPOR4,TIVIBUSPOR1TICARI,TIVIBUSPOR2TICARI,"
                    + "TIVIBUSPOR3TICARI,TIVIBUSPOR4TICARI,TARAFTAR,TARAFTAR2,TARAFTAR3,EUROSPORT1,"
                    + "EUROSPORT2,SPORSMART,SPORSMART2,COSMOSPORTS,FIGHTNETWORK,TICARIBEINSPORTS1,"
                    + "TICARIBEINSPORTS2,TICARIBEINSPORTS3,TICARIBEINSPORTS4,TICARIBEINSPORTS5,"
                    + ""},
            {"Çocuk", ",TRTCOCUK,TRTDIYANETCOCUK,MINIKAGO,MINIKACOCUK,CARTOONNETWORK,STOON,KIDSARENA,"
                    + "JUNIORWORLD,UMKA,CARTOONITO,DISNEYJUNIOR,NICKJR,NICKTOONS,NICKELODEON,BABY,"
                    + "MOONBUG,COCUKSMART,AZOOMEE,BBCCBEEBIES,DAVINCI,"},
            {"Müzik", ",TRTMUZIK,POWERTURK,NR1TURK,TNTMUSIC,CANTEMPO,DREAM,MCMTOP,MEZZO,"},
            {"Belgesel", ",TRTBELGESEL,TGRTBELGESEL,DMAX,TLC,CGTNDOCUMENTARY,CIFTCI,AGRO,TARIMORMANEKRANI,"
                    + "KOY,SOMINEKEYFI,TRTGENC,TRTEBA,TRTULTRA,YARISTAYIZ,NATGEO,NATGEOWILD,WILD,"
                    + "DISCOVERY,DISCOVERYCHANNEL,VIASATHISTORY,TARIH,BBCEARTH,LOVENATURE,NATUREESCAPE,"
                    + "DOCUSCREEN,ID,HABITAT,YABAN,"},
            {"Dini", ",DIYANET,SEMERKAND,SEMERKANDWAY,LALEGUL,REHBER,IKRA,KUDUS,ILKE,VAV,ALQURANALKAREEM,"
                    + "ALSUNNAHALNABAWIYAH,CEM,SERCEM,SAT7TURK,RHEMA,CHARISMA,LUMENCHRISTI,PRAISE,"
                    + "DIVINEHAND,SEBIOBA,AOM,GHC,TYTTURK,BIKANAL,KADIRGA,ALUMMA,EZIOKWU,KPEGAH,"
                    + "WITNESSEYE,"},
            {"Film/Dizi", ",SINEMA1001,SINEMA1002,SINEMAAILE,SINEMA2,SINEMAYERLI,SINEMAAILE2,SINEMAKOMEDI,"
                    + "SINEMAYERLI2,SINEMAKOMEDI2,SINEMAAKSIYON2,SINEMA,SINEMAAKSIYON,BEINMOVIESTURK,"
                    + "BEINMOVIESSTARS,BEINMOVIESPREMIERE,BEINMOVIESPREMIERE2,BEINSERIES1,BEINSERIES2,"
                    + "BEINBOXOFFICE,BEINIZ,BEINHE,BEINGURME,FX,BBCFIRST,EPICDRAMA,MOVIETURK,MOVIECLASSIC,"
                    + "FILMSCREEN,DIZISMARTMAX,FASHION,COSMOEN,BEIN,BEINSPORTS,BEINSPORTS1,BEINSPORTS2,"
                    + "BEINSPORTS3,BEINSPORTS4,BEINSPORTS5,BEINSPORTSMAX1,BEINSPORTSMAX2,BEINSPORTSINTERNATIONAL,"
                    + "BEINSPORTSINTERNATIONALTICARI,"}
    };
    // "Ulusal kanallar basa" sirasi (sade adlar)
    private static final String[] NATIONAL = {
            "TRT1", "ATV", "KANALD", "SHOW", "STAR", "NOW", "TV8", "8", "KANAL7",
            "TEVE2", "BEYAZ", "A2", "TV85", "85", "360", "TRTHABER", "TRT2"
    };
    private static final int[] OTHER_COLORS = {
            0xFF3949AB, 0xFFF4511E, 0xFF00ACC1, 0xFF5E35B1, 0xFF6D4C41, 0xFFC0177A
    };
    private static final Locale TURKISH = new Locale("tr", "TR");

    // Tema renkleri
    private static final int BACKGROUND = 0xFF0B1020;
    private static final int SURFACE = 0xFF172038;
    private static final int ACCENT = 0xFFFF8A00;
    private static final String LOGO_LINE = "#logo=";
    private static final String LOCK_LINE = "#kilit=";
    private static final String HIDDEN_LINE = "#gizli=";
    private static final String HIDDEN = "🙈 Gizli";
    private static final String[] SIZES = {"Sığdır", "Doldur (esnet)", "Yakınlaştır (kenarları kırp)"};
    private static final int TEXT = 0xFFFFFFFF;
    private static final int MUTED = 0xFF93A0C4;

    // Uygulama acik kaldikca baglanti da acik kalmali.
    // Kumanda baglaninca ekran yeniden kurulabilir, bu yuzden static.
    private static UsbDeviceConnection connection;
    private static volatile boolean ready;
    // Tuner isleri sirayla tek bir is parcaciginda yapilir
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();

    private static class Reminder {
        long at;
        String time;
        String key;
        String channel;
        String programme;
        // Zamanli kayitta dosya ve sure; hatirlatmada bos
        Uri file;
        int minutes;
    }

    private static class Channel {
        int frequency;
        int symbolRate;
        int service;
        int pmt;
        int video;
        int audio;
        boolean vertical;
        String name;
        // 0: sifresiz TV, 'R': radyo, 'S': sifreli
        char type;
        // Resmi listeden geldi: servis numarasi ilk acilista bulunur
        boolean listed;

        String polarization() {
            return vertical ? "V" : "H";
        }

        String key() {
            // liste kanallarinda anahtar servis bulununca da degismez
            return frequency + (vertical ? "V" : "") + "|"
                    + (!listed ? String.valueOf(service)
                    // PID yazilmadan elle eklenenler ada gore ayrilir
                    : video == 0x1FFF && audio == 0x1FFF ? "n" + name
                    : "p" + video + "." + audio);
        }

        String line() {
            String marks = (vertical ? "V" : "") + (type == 0 ? "" : String.valueOf(type))
                    + (listed ? "P" : "");
            return frequency + marks + "|" + symbolRate + "|" + service + "|" + pmt
                    + "|" + video + "|" + audio + "|" + name;
        }

        static Channel parse(String line) {
            String[] part = line.trim().split("\\|", 7);
            if (part.length < 7) {
                return null;
            }
            try {
                Channel c = new Channel();
                c.vertical = part[0].contains("V");
                c.type = part[0].contains("R") ? 'R' : part[0].contains("S") ? 'S' : 0;
                c.listed = part[0].contains("P");
                c.frequency = Integer.parseInt(part[0].replaceAll("[VRSP]", ""));
                c.symbolRate = Integer.parseInt(part[1]);
                c.service = Integer.parseInt(part[2]);
                c.pmt = Integer.parseInt(part[3]);
                c.video = Integer.parseInt(part[4]);
                c.audio = Integer.parseInt(part[5]);
                c.name = part[6];
                return c;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    // Butun kanallar ve aramaya gore ekranda gorunenler
    private final List<Channel> channels = new ArrayList<>();
    private final List<Channel> shown = new ArrayList<>();
    // Ekran yeniden kurulursa ayni kanal tekrar acilsin
    private static String currentKey;
    // Onceki kanal ve sifresi girilmis kanal
    private static String previousKey;
    private static String unlockedKey;
    private PlayerView playerView;
    // Canaksiz radyo ekrani denemesi
    private boolean radioDemo;
    // Kayit izleniyor mu (canli yayin degil)
    private boolean playingFile;
    private AlertDialog pinDialog;
    private boolean inPip;
    private boolean started;
    private boolean resumeOnStart;
    // Resim secilirken ekran yeniden kurulabilir
    private static String logoName;
    // Ayni kanalin fazla kopyalari: ana listede gosterilmez
    private final Set<Channel> copies = new HashSet<>();
    // Secili kategori sekmesi
    private static String category = ALL;
    // Kayit ve uyku zamani ekran yeniden kurulsa da surer
    private static volatile boolean recording;
    private static long sleepAt;
    // Hatirlatmalar ekran yeniden kurulsa da durur
    private static final List<Reminder> reminders = new ArrayList<>();
    // Zamanli kayit: dosya secilirken bekleyen ve kaydin bitis ani
    private static Reminder pendingRecord;
    private static long recordUntil;
    private AlertDialog reminderDialog;
    // Okunan logolar tekrar tekrar diskten okunmasin
    private final Map<String, Bitmap> logos = new HashMap<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StringBuilder typed = new StringBuilder();

    private UsbManager usbManager;
    private TextView status;
    private TextView title;
    private LinearLayout playingBadge;
    private LinearLayout tabs;
    private LinearLayout banner;
    // Bilgi kutusundaki canli sinyal satiri; kutu istenirse ekranda kalir
    private TextView signalLine;
    private QualityBar signalBar;
    private boolean bannerStays;
    private LinearLayout bar;
    private float touchX;
    private float touchY;
    private TextView info;
    private AlertDialog signalDialog;
    private LinearLayout signalPanel;
    private TextView signalBig;
    private TextView signalGrade;
    private TextView signalDetail;
    private String signalWhere;
    private QualityBar signalGauge;
    private ToneGenerator tones;
    private int signal;
    private int bestSignal;
    private boolean beeps;
    private Button prepare;
    private EditText search;
    private ListView listView;
    private ArrayAdapter<Channel> adapter;
    private volatile boolean scanning;
    private volatile boolean stopRequested;
    private int playRequest;
    private ExoPlayer player;
    private DynamicsProcessing leveller;
    // Duraklatma: yayin gecici dosyaya yazilir, oradan devam edilir
    private volatile boolean shifting;
    private volatile Thread shiftWriter;
    private String shiftKey;
    private boolean shiftPlaying;
    private AlertDialog shiftDialog;
    private LinearLayout root;
    private LinearLayout controls;
    private boolean fullScreen;
    // Uygulama acilirken ekran dik miydi
    private boolean startPortrait;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                start();
            } else {
                status.setText("USB izni verilmedi.");
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Koyu tema: acilan pencereler de koyu olur
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(savedInstanceState);
        startPortrait = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_PORTRAIT;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);

        // Tabletin cozemedigi MP2 sesini FFmpeg cozucusu cozer
        DefaultRenderersFactory renderers = new DefaultRenderersFactory(this)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);
        player = new ExoPlayer.Builder(this, renderers).build();
        AudioManager sound = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int session = sound.generateAudioSessionId();
        player.setAudioSessionId(session);
        if (preferences().getBoolean("level", false)) {
            level(true);
        }
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                Channel c = playingFile ? null : current();
                currentKey = null;
                String message = "Oynatma hatası: " + error.getErrorCodeName();
                status.setText(message);
                if (c == null || !ready || scanning) {
                    return;
                }
                status.setText(message + "\nTeşhis yapılıyor, 5 saniye bekle...");
                int request = playRequest;
                worker.execute(() -> {
                    String report = diagnose(c, findServices(4));
                    runOnUiThread(() -> {
                        if (request == playRequest) {
                            status.setText(message + "\n" + report);
                        }
                    });
                });
            }
        });
        playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        playerView.setFocusable(false);
        playerView.setBackgroundColor(Color.BLACK);
        applySize(preferences().getInt("size", 0));
        // Goruntuye dokununca tam ekran, tekrar dokununca liste
        // Listede dokununca tam ekran, tam ekranda dokununca dugmeler gelir
        playerView.setOnClickListener(v -> {
            if (fullScreen) {
                showBar();
            } else {
                setFullScreen(true);
            }
        });
        // Saga sola kaydirma kanal, yukari asagi kaydirma ses
        playerView.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                touchX = event.getX();
                touchY = event.getY();
            } else if (event.getAction() == MotionEvent.ACTION_UP) {
                float across = event.getX() - touchX;
                float down = event.getY() - touchY;
                if (Math.max(Math.abs(across), Math.abs(down)) < dp(48)) {
                    v.performClick();
                } else if (Math.abs(across) > Math.abs(down)) {
                    step(across < 0 ? 1 : -1);
                } else if (touchX < v.getWidth() / 2f) {
                    // sol yarida yukari asagi parlaklik
                    brightness(down < 0 ? 0.15f : -0.15f);
                } else {
                    volume(down < 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
                }
            }
            return true;
        });

        // Tam ekranda kanal bilgisi goruntunun altinda gorunur
        banner = new LinearLayout(this);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBaselineAligned(false);
        banner.setBackground(box(0xE60B1020, ACCENT, 2));
        banner.setPadding(dp(16), dp(12), dp(16), dp(12));
        banner.setVisibility(View.GONE);
        FrameLayout screen = new FrameLayout(this);
        screen.addView(playerView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams bannerSize = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        bannerSize.setMargins(dp(24), 0, dp(24), dp(24));
        // Radyoda goruntu yok: siyah ekran yerine radyo ekrani
        screen.addView(new RadioScreen(), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        screen.addView(banner, bannerSize);
        bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setVisibility(View.GONE);
        barButton("⏮", () -> step(-1));
        barButton("⏭", () -> step(1));
        barButton("⇄", this::playPrevious);
        barButton("🔉", () -> volume(AudioManager.ADJUST_LOWER));
        barButton("🔊", () -> volume(AudioManager.ADJUST_RAISE));
        barButton("🔇", () -> volume(AudioManager.ADJUST_TOGGLE_MUTE));
        barButton("⛶", this::nextSize);
        barButton("📊", this::toggleBanner);
        barButton("☰", () -> setFullScreen(false));
        FrameLayout.LayoutParams barSize = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        barSize.setMargins(dp(8), dp(16), dp(8), 0);
        screen.addView(bar, barSize);

        // Ust cubuk: baslik ve dugmeler
        TextView logo = label("UYDU TV", 22, ACCENT);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        logo.setSingleLine(true);
        logo.setTextSize(19);
        logo.setLetterSpacing(0.08f);

        prepare = styledButton("⚡ Hazırla");
        prepare.setOnClickListener(v -> start());
        prepare.setVisibility(ready ? View.GONE : View.VISIBLE);

        Button menu = styledButton("☰  Menü");
        menu.setOnClickListener(v -> showMenu());

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(logo, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        header.addView(prepare, spaced());
        header.addView(menu, spaced());

        // Su an izlenen kanal karti
        title = label("", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        status = label(ready ? "TUNER HAZIR! Bir kanal seç."
                : "Tuner'ı takıp '⚡ Hazırla' düğmesine bas.", 14, TEXT);
        LinearLayout playingTexts = new LinearLayout(this);
        playingTexts.setOrientation(LinearLayout.VERTICAL);
        playingTexts.addView(title);
        playingTexts.addView(status);
        info = label("", 13, TEXT);
        info.setVisibility(View.GONE);
        playingTexts.addView(info);
        playingBadge = new LinearLayout(this);
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0xFFE65100, 0xFFAD1457});
        glow.setCornerRadius(dp(16));
        card.setBackground(glow);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.addView(playingBadge);
        card.addView(playingTexts, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        search = new EditText(this);
        search.setHint("🔍  Kanal ara...");
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setBackground(focusable(SURFACE));
        search.setPadding(dp(16), dp(10), dp(16), dp(10));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refresh();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        adapter = new ArrayAdapter<Channel>(this, 0, new ArrayList<>()) {
            @Override
            public View getView(int position, View old, ViewGroup parent) {
                return channelRow(getItem(position));
            }
        };
        listView = new ListView(this);
        listView.setAdapter(adapter);
        listView.setDivider(new ColorDrawable(Color.TRANSPARENT));
        listView.setDividerHeight(dp(6));
        // Kumandayla gezerken secili satir turuncu cerceveli olur
        listView.setSelector(selector());
        listView.setDrawSelectorOnTop(true);
        // Kisa basinca izle, uzun basinca kanal ayarlari
        listView.setOnItemClickListener((parent, view, position, id) -> {
            Channel c = shown.get(position);
            hideKeyboard();
            if (c.key().equals(currentKey)) {
                setFullScreen(true);
            } else {
                play(c);
            }
        });
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            showChannelMenu(shown.get(position));
            return true;
        });

        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(dp(14), dp(8), dp(14), dp(8));
        controls.addView(header);
        controls.addView(card, gapAbove());
        controls.addView(search, gapAbove());
        tabs = new LinearLayout(this);
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.addView(tabs);
        controls.addView(tabScroll, gapAbove());
        buildTabs();
        LinearLayout.LayoutParams listSize = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        listSize.topMargin = dp(8);
        controls.addView(listView, listSize);

        // Yan tutulursa goruntu solda, liste sagda
        boolean wide = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int across = wide ? 0 : LinearLayout.LayoutParams.MATCH_PARENT;
        int down = wide ? LinearLayout.LayoutParams.MATCH_PARENT : 0;
        root = new LinearLayout(this);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);
        root.addView(screen, new LinearLayout.LayoutParams(
                across, down, wide ? 3 : 2));
        root.addView(controls, new LinearLayout.LayoutParams(
                across, down, wide ? 2 : 3));
        setContentView(root);

        loadChannels(preferences().getString("channels", ""));
        refresh();
        listView.requestFocus();

        IntentFilter filter = new IntentFilter(ACTION_USB);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }

        handler.post(watch);
        handler.post(remind);
        if (sleepAt > 0) {
            handler.postDelayed(sleep, Math.max(0, sleepAt - System.currentTimeMillis()));
        }

        Channel last = current();
        if (ready && last != null) {
            play(last);
        } else if (connection == null) {
            // Tuner takili ve izin verilmisse kendiliginden hazirlanir
            for (UsbDevice device : usbManager.getDeviceList().values()) {
                if (device.getVendorId() == VENDOR_ID && device.getProductId() == PRODUCT_ID
                        && usbManager.hasPermission(device)) {
                    start();
                    break;
                }
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView label(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    // Yuvarlak koseli kutu
    private GradientDrawable box(int color, int stroke, int width) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(12));
        if (width > 0) {
            shape.setStroke(dp(width), stroke);
        }
        return shape;
    }

    // Uzerine gelince turuncu cerceve alan zemin
    private Drawable focusable(int color) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, box(ACCENT, ACCENT, 0));
        states.addState(new int[] {android.R.attr.state_focused}, box(color, ACCENT, 3));
        states.addState(new int[] {}, box(color, ACCENT, 0));
        return states;
    }

    // Kanal listesindeki secim cercevesi
    private Drawable selector() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed},
                box(0x55FF8A00, ACCENT, 2));
        states.addState(new int[] {android.R.attr.state_focused},
                box(0x22FF8A00, ACCENT, 3));
        states.addState(new int[] {}, new ColorDrawable(Color.TRANSPARENT));
        return states;
    }

    private Button styledButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTextColor(TEXT);
        button.setBackground(focusable(SURFACE));
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        return button;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        size.leftMargin = dp(8);
        return size;
    }

    private LinearLayout.LayoutParams gapAbove() {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        size.topMargin = dp(8);
        return size;
    }

    // Listedeki bir kanal satiri: numara, isim, frekans
    private View channelRow(Channel c) {
        boolean playing = c.key().equals(currentKey);
        boolean big = preferences().getBoolean("big", false);

        TextView number = label(String.valueOf(channels.indexOf(c) + 1), big ? 21 : 15,
                playing ? BACKGROUND : ACCENT);
        number.setTypeface(Typeface.DEFAULT_BOLD);
        number.setGravity(Gravity.CENTER);
        number.setBackground(box(playing ? ACCENT : BACKGROUND, ACCENT, 0));

        TextView name = label(c.name, big ? 25 : 18, playing ? ACCENT : TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        TextView detail = label(c.frequency + " " + c.polarization() + "  •  " + c.symbolRate
                + (c.type == 'R' ? "  •  Radyo" : c.type == 'S' ? "\n🔒 ŞİFRELİ KANAL" : ""),
                big ? 16 : 12, c.type == 'S' ? 0xFFFF6E6E : MUTED);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        texts.addView(name);
        texts.addView(detail);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setBackground(box(SURFACE, ACCENT, playing ? 2 : 0));
        row.addView(number, new LinearLayout.LayoutParams(dp(big ? 58 : 44), dp(big ? 46 : 36)));
        LinearLayout.LayoutParams badgeSize =
                new LinearLayout.LayoutParams(dp(big ? 58 : 46), dp(big ? 58 : 46));
        badgeSize.leftMargin = dp(10);
        row.addView(badge(c.name), badgeSize);
        row.addView(texts, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (isFavorite(c)) {
            TextView star = label("★", 20, 0xFFFFD54F);
            star.setPadding(0, 0, dp(8), 0);
            row.addView(star);
        }
        if (dead().contains(c.key())) {
            row.addView(label("⚠", 18, 0xFFFFB300));
        }
        if (isLocked(c)) {
            row.addView(label("🔒", 18, MUTED));
        }
        if (playing) {
            row.addView(label("▶", 20, ACCENT));
        }
        return row;
    }

    // Kanalin logosu: secilen resim, yoksa renkli harf simgesi
    private View badge(String name) {
        Bitmap picture = logo(name);
        if (picture != null) {
            ImageView image = new ImageView(this);
            image.setImageBitmap(picture);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // acik renkli logo koyu zemine, koyu renkli logo beyaz zemine konur
            image.setBackground(box(isLight(picture) ? BACKGROUND : 0xFFFFFFFF, ACCENT, 0));
            image.setPadding(dp(3), dp(3), dp(3), dp(3));
            return image;
        }
        String kind = categoryOf(name);
        // "Diger" kanallari gri kalmasin: adina gore canli bir renk alir
        int color = kind.equals(OTHER)
                ? OTHER_COLORS[Math.floorMod(logoKey(name).hashCode(), OTHER_COLORS.length)]
                : categoryColor(kind);
        String text = initials(name);
        TextView letters = label(text, text.length() > 2 ? 15 : 19, TEXT);
        letters.setTypeface(Typeface.DEFAULT_BOLD);
        letters.setGravity(Gravity.CENTER);
        // Harflerin altindaki koyu golge kabartma gorunumu verir
        letters.setShadowLayer(dp(1), dp(1), dp(2), shade(color, 0.3f));
        letters.setBackground(glossy(color));
        return letters;
    }

    // Saydam olmayan noktalarin ortalama parlakligi; saydam yeri olmayan resim beyazda kalir
    private boolean isLight(Bitmap picture) {
        long total = 0;
        int solid = 0;
        boolean clear = false;
        int stepX = Math.max(1, picture.getWidth() / 48);
        int stepY = Math.max(1, picture.getHeight() / 48);
        for (int y = 0; y < picture.getHeight(); y += stepY) {
            for (int x = 0; x < picture.getWidth(); x += stepX) {
                int color = picture.getPixel(x, y);
                if (Color.alpha(color) < 128) {
                    clear = true;
                    continue;
                }
                total += (Color.red(color) * 299 + Color.green(color) * 587
                        + Color.blue(color) * 114) / 1000;
                solid++;
            }
        }
        return clear && solid > 0 && total / solid > 160;
    }

    // Kanal simgesinin rengi turune gore
    private int categoryColor(String kind) {
        switch (kind) {
            case "Ulusal":
                return 0xFF1E88E5;
            case "Haber":
                return 0xFFE53935;
            case "Spor":
                return 0xFF43A047;
            case "Çocuk":
                return 0xFFFB8C00;
            case "Müzik":
                return 0xFF8E24AA;
            case "Belgesel":
                return 0xFF00897B;
            case "Dini":
                return 0xFF7C9A2E;
            case "Film/Dizi":
                return 0xFFD81B60;
            default:
                return 0xFF546E7A;
        }
    }

    // Rengi koyultur (amount 1'den kucuk)
    private int shade(int color, float amount) {
        return Color.rgb(Math.round(Color.red(color) * amount),
                Math.round(Color.green(color) * amount),
                Math.round(Color.blue(color) * amount));
    }

    // Rengi beyaza yaklastirir
    private int lighten(int color, float amount) {
        return Color.rgb(Color.red(color) + Math.round((255 - Color.red(color)) * amount),
                Color.green(color) + Math.round((255 - Color.green(color)) * amount),
                Color.blue(color) + Math.round((255 - Color.blue(color)) * amount));
    }

    // Parlak 3 boyutlu dugme zemini; her boyutta ayni gorunur
    private Drawable glossy(int color) {
        final int light = lighten(color, 0.45f);
        final int dark = shade(color, 0.4f);
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF area = new RectF();

            @Override
            public void draw(Canvas canvas) {
                float width = getBounds().width();
                float height = getBounds().height();
                if (width <= 0 || height <= 0) {
                    return;
                }
                float round = width * 0.24f;
                area.set(getBounds());
                paint.setShader(new RadialGradient(
                        area.left + width * 0.35f, area.top + height * 0.25f, width * 0.95f,
                        new int[] {light, color, dark}, new float[] {0f, 0.45f, 1f},
                        Shader.TileMode.CLAMP));
                canvas.drawRoundRect(area, round, round, paint);
                // ustteki isik yansimasi
                paint.setShader(null);
                paint.setColor(0x38FFFFFF);
                area.set(getBounds().left + width * 0.14f, getBounds().top + height * 0.07f,
                        getBounds().right - width * 0.14f, getBounds().top + height * 0.34f);
                canvas.drawOval(area, paint);
            }

            @Override
            public void setAlpha(int alpha) {
            }

            @Override
            public void setColorFilter(ColorFilter filter) {
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }

    // "TRT 1 HD" -> "T1", "ZAROK TV" -> "ZA"
    private String initials(String name) {
        List<String> words = new ArrayList<>();
        for (String word : name.trim().split("[^\\p{L}\\p{N}]+")) {
            String upper = word.toUpperCase(TURKISH);
            if (!upper.isEmpty() && !upper.equals("HD") && !upper.equals("SD")
                    && !upper.equals("TV")) {
                words.add(upper);
            }
        }
        if (words.isEmpty()) {
            return "TV";
        }
        String first = words.get(0);
        if (words.size() > 1) {
            return first.substring(0, 1) + words.get(1).substring(0, 1);
        }
        return first.substring(0, Math.min(2, first.length()));
    }

    // Ayni adli kanallar (farkli frekanslar) ayni logoyu kullanir
    private String logoKey(String name) {
        return name.trim().toLowerCase(TURKISH);
    }

    private File logoFile(String name) {
        StringBuilder safe = new StringBuilder("logo-");
        for (char letter : logoKey(name).toCharArray()) {
            safe.append(Integer.toHexString(letter)).append('_');
        }
        return new File(getFilesDir(), safe.append(".png").toString());
    }

    private Bitmap logo(String name) {
        String key = logoKey(name);
        if (!logos.containsKey(key)) {
            File file = logoFile(name);
            logos.put(key, file.exists() ? BitmapFactory.decodeFile(file.getPath()) : null);
        }
        return logos.get(key);
    }

    private void chooseLogo(Channel c) {
        logoName = c.name;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        startActivityForResult(intent, REQUEST_LOGO);
    }

    private void explainLogos() {
        new AlertDialog.Builder(this)
                .setTitle("Toplu logo ekle")
                .setMessage("Her resmin adı kanalın adı olmalı. Örnek:\n\n"
                        + "TRT 1.png\nHABER TÜRK.jpg\n\n"
                        + "HD ve TV yazıp yazmaman fark etmez. Sonraki ekranda bir resme "
                        + "basılı tut, sonra diğerlerine dokunarak hepsini seç.")
                .setPositiveButton("Resimleri seç", (dialog, which) -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("image/*");
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION);
                    startActivityForResult(intent, REQUEST_LOGOS);
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private String fileName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                return name == null ? "" : name;
            }
        }
        return "";
    }

    private Set<String> channelsNamed(String wanted) {
        Set<String> names = new LinkedHashSet<>();
        for (Channel c : channels) {
            if (!wanted.isEmpty() && plain(c.name).equals(wanted)) {
                names.add(c.name);
            }
        }
        return names;
    }

    // Resimleri dosya adina gore kanallarla eslestirir
    private void addLogos(List<Uri> pictures) {
        int added = 0;
        List<String> unmatched = new ArrayList<>();
        for (Uri uri : pictures) {
            String file = "";
            try {
                file = fileName(uri);
                // uzantiyi ve indirme ekini at: "TRT 1 (2).png" -> "TRT 1"
                String base = file.replaceFirst("\\.[A-Za-z0-9]+$", "")
                        .replaceFirst("\\s*\\(\\d+\\)$", "");
                Set<String> names = channelsNamed(plain(base));
                if (names.isEmpty()) {
                    // hazir logo paketlerindeki ulke eki: "trt-1-tr" -> "trt-1"
                    names = channelsNamed(plain(base.replaceFirst("[-_ ][Tt][Rr]$", "")));
                }
                boolean saved = false;
                for (String name : names) {
                    saved |= saveLogo(uri, name);
                }
                if (saved) {
                    added++;
                } else {
                    unmatched.add(file);
                }
            } catch (IOException | RuntimeException e) {
                unmatched.add(file);
            }
        }
        refresh();
        status.setText(added + " logo eklendi.");
        if (!unmatched.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle(unmatched.size() + " resim eklenemedi")
                    .setMessage("Adı bir kanalla eşleşmedi ya da açılamadı:\n\n"
                            + String.join("\n", unmatched))
                    .setPositiveButton("Tamam", null)
                    .show();
        }
    }

    // Secilen resmi kucultup uygulamanin icine kaydeder
    private boolean saveLogo(Uri uri, String name) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, options);
        }
        int largest = Math.max(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (largest / options.inSampleSize > 384) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        Bitmap picture;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            picture = BitmapFactory.decodeStream(in, null, options);
        }
        if (picture == null) {
            status.setText("Bu resim açılamadı.");
            return false;
        }
        try (OutputStream out = new FileOutputStream(logoFile(name))) {
            picture.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        logos.remove(logoKey(name));
        refresh();
        status.setText("Logo eklendi: " + name);
        return true;
    }

    private void removeLogo(String name) {
        File file = logoFile(name);
        if (file.exists() && !file.delete()) {
            toast("Logo silinemedi");
        }
        logos.remove(logoKey(name));
        refresh();
    }

    // Sinyal ve program bilgisini iki saniyede bir yeniler
    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            // Arama ya da test baska frekansa gecerse birikim atilir
            if (shifting && (scanning || !shiftKey.equals(currentKey))) {
                endTimeshift();
            }
            if (ready && currentKey != null && !scanning) {
                String text = signalText(snr());
                String programme = programme();
                if (!programme.isEmpty()) {
                    text = programme + "\n" + text;
                }
                info.setText(recording ? "⏺ KAYIT SÜRÜYOR\n" + text : text);
                info.setVisibility(View.VISIBLE);
                // Sinyali tuner'dan yeniden okur, yoksa deger degismez
                worker.execute(() -> readSignal());
                if (signalLine != null) {
                    showQuality(snr());
                }
            } else {
                info.setVisibility(View.GONE);
            }
            handler.postDelayed(this, 1000);
        }
    };

    // [sinyal, baslangic, bitis, program, sonraki saat, sonraki program]
    private String[] tunerStatus() {
        byte[] bytes = getStatus();
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            // Turkce yayinlarin cogu bu kodlamayi kullanir
            text = new String(bytes, Charset.forName("windows-1254"));
        }
        return text.split("\n", -1);
    }

    private int snr() {
        try {
            return Integer.parseInt(tunerStatus()[0]);
        } catch (NumberFormatException e) {
            return -10000;
        }
    }

    private String signalText(int snr) {
        if (snr <= -10000) {
            return "Sinyal ölçülüyor...";
        }
        int full = Math.max(0, Math.min(10, Math.round(snr / 160f)));
        StringBuilder bar = new StringBuilder("Sinyal ");
        for (int i = 0; i < 10; i++) {
            bar.append(i < full ? '▮' : '▯');
        }
        // Kalite yuzdesi dB degerinden hesaplanir (16 dB ve ustu %100)
        int quality = Math.max(0, Math.min(100, Math.round(snr / 16f)));
        return bar.append(String.format(TURKISH, "  Kalite %%%d  •  %.1f dB",
                quality, snr / 100f)).toString();
    }

    private String programme() {
        if (!ready) {
            return "";
        }
        String[] part = tunerStatus();
        if (part.length < 6) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        if (!part[3].isEmpty() && !part[3].startsWith("Waiting")) {
            text.append("Şimdi ").append(local(part[1])).append('-')
                    .append(local(part[2])).append("  ").append(part[3]);
        }
        if (!part[5].isEmpty() && !part[5].startsWith("Waiting")) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append("Sonra ").append(local(part[4])).append("  ").append(part[5]);
        }
        return text.toString();
    }

    // Yayindaki saatler UTC; tabletin saatine cevrilir
    private String local(String utc) {
        try {
            int minutes = Integer.parseInt(utc.substring(0, 2)) * 60
                    + Integer.parseInt(utc.substring(3, 5))
                    + TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
            minutes = Math.floorMod(minutes, 24 * 60);
            return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
        } catch (RuntimeException e) {
            return utc;
        }
    }

    private void showProgramme() {
        Channel c = current();
        String text = c == null ? "Önce bir kanal aç." : programme();
        new AlertDialog.Builder(this)
                .setTitle(c == null ? "Program bilgisi" : c.name)
                .setMessage(text.isEmpty()
                        ? "Program bilgisi henüz gelmedi ya da kanal yayınlamıyor." : text)
                .setPositiveButton("Tamam", null)
                .show();
    }

    // Siradaki programin baslama ani (yayindaki saat UTC)
    private long startTime(String utc) {
        String time = local(utc);
        Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, Integer.parseInt(time.substring(0, 2)));
        day.set(Calendar.MINUTE, Integer.parseInt(time.substring(3, 5)));
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        // Saat cok gerideyse program gece yarisindan sonradir
        if (day.getTimeInMillis() < System.currentTimeMillis() - 60 * 60000L) {
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return day.getTimeInMillis();
    }

    // Acik kanaldaki siradaki program; bilgi yoksa null
    private Reminder nextProgramme() {
        Channel c = current();
        if (c == null || !ready) {
            return null;
        }
        String[] part = tunerStatus();
        if (part.length < 6 || part[5].isEmpty() || part[5].startsWith("Waiting")) {
            return null;
        }
        try {
            Reminder next = new Reminder();
            next.at = startTime(part[4]);
            next.time = local(part[4]);
            next.key = c.key();
            next.channel = c.name;
            next.programme = part[5];
            return next;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void showReminders() {
        Reminder next = nextProgramme();
        for (Reminder r : reminders) {
            if (next != null && r.key.equals(next.key) && r.at == next.at) {
                next = null;
                break;
            }
        }
        Reminder add = next;
        List<String> items = new ArrayList<>();
        if (add != null) {
            items.add("➕  Hatırlat: " + add.time + "  " + add.programme + "  (" + add.channel + ")");
        }
        for (Reminder r : reminders) {
            items.add("✖  İptal et: " + (r.file != null ? "⏺ " : "") + r.time + "  " + r.programme + "  (" + r.channel + ")");
        }
        if (items.isEmpty()) {
            toast("Önce bir kanal aç ve program bilgisinin gelmesini bekle");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Program hatırlatma")
                .setItems(items.toArray(new String[0]), (dialog, which) -> {
                    if (add != null && which == 0) {
                        reminders.add(add);
                        toast(add.time + " için hatırlatılacak. Uygulamayı kapatma.");
                        return;
                    }
                    int index = which - (add != null ? 1 : 0);
                    if (index < reminders.size()) {
                        Reminder removed = reminders.remove(index);
                        if (removed.file != null) {
                            deleteEmpty(removed.file);
                        }
                        toast("İptal edildi");
                    }
                })
                .setNegativeButton("Kapat", null)
                .show();
    }

    // Saati gelen hatirlatmayi on bes saniyede bir kontrol eder
    private final Runnable remind = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            if (recording && recordUntil > 0 && now >= recordUntil) {
                recordUntil = 0;
                stopRecording();
                toast("Zamanlı kayıt bitti");
            }
            // Uygulama ekranda degilse bekletilir, donunce gosterilir
            if (started && !inPip) {
                for (int i = 0; i < reminders.size(); i++) {
                    Reminder r = reminders.get(i);
                    if (r.at <= now) {
                        reminders.remove(i);
                        if (now - r.at < 30 * 60000L) {
                            if (r.file != null) {
                                startTimed(r);
                            } else {
                                announce(r);
                            }
                            break;
                        }
                        i--;
                    }
                }
            }
            handler.postDelayed(this, 15000);
        }
    };

    private void announce(Reminder r) {
        if (reminderDialog != null) {
            reminderDialog.dismiss();
        }
        reminderDialog = new AlertDialog.Builder(this)
                .setTitle("🔔 Şimdi başlıyor")
                .setMessage(r.time + "  " + r.programme + "\n" + r.channel
                        + (recording ? "\n\nBaşka kanala geçersen kayıt durur." : ""))
                .setPositiveButton("İzle", (dialog, which) -> {
                    for (Channel c : channels) {
                        if (c.key().equals(r.key)) {
                            play(c);
                            return;
                        }
                    }
                    toast("Kanal listede bulunamadı");
                })
                .setNegativeButton("Kapat", null)
                .show();
    }

    // Canli yayini duraklat: o andan sonrasi dosyaya yazilir
    private void pauseLive() {
        if (shifting) {
            player.pause();
            askResume();
            return;
        }
        Channel c = current();
        if (c == null) {
            toast("Önce bir kanal aç");
            return;
        }
        if (recording) {
            toast("Kayıt sürerken duraklatılamaz");
            return;
        }
        File file = new File(getCacheDir(), "duraklat.ts");
        DatagramSocket socket = null;
        OutputStream out;
        try {
            socket = new DatagramSocket(RECORD_PORT, InetAddress.getByName("127.0.0.1"));
            socket.setSoTimeout(500);
            socket.setReceiveBufferSize(4 * 1024 * 1024);
            out = new FileOutputStream(file);
        } catch (IOException e) {
            if (socket != null) {
                socket.close();
            }
            toast("Duraklatılamadı, biraz sonra tekrar dene");
            return;
        }
        player.pause();
        shifting = true;
        shiftPlaying = false;
        shiftKey = c.key();
        DatagramSocket in = socket;
        Thread writer = new Thread(() -> {
            byte[] buffer = new byte[2048];
            long size = 0;
            try (DatagramSocket source = in; OutputStream target = out) {
                while (shiftWriter == Thread.currentThread()) {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    try {
                        source.receive(packet);
                    } catch (SocketTimeoutException e) {
                        continue;
                    }
                    target.write(buffer, 0, packet.getLength());
                    size += packet.getLength();
                    if (size > SHIFT_LIMIT || (size % (50 << 20) < packet.getLength()
                            && file.getParentFile().getUsableSpace() < 300L << 20)) {
                        handler.post(() -> toast("Duraklatma sınırı doldu"));
                        break;
                    }
                }
            } catch (IOException e) {
                handler.post(() -> toast("Duraklatma hatası: " + e.getMessage()));
            }
        });
        shiftWriter = writer;
        writer.start();
        status.setText("⏸ Duraklatıldı: " + c.name);
        askResume();
    }

    private void askResume() {
        shiftDialog = new AlertDialog.Builder(this)
                .setTitle("⏸ Yayın duraklatıldı")
                .setMessage("Devam edince kaldığın yerden izlersin.")
                .setPositiveButton("▶ Devam et", (dialog, which) -> resumeShifted())
                .setNegativeButton("Canlıya dön", (dialog, which) -> goLive())
                .setCancelable(false)
                .show();
    }

    private void resumeShifted() {
        if (!shifting) {
            return;
        }
        if (!shiftPlaying) {
            shiftPlaying = true;
            File file = new File(getCacheDir(), "duraklat.ts");
            DataSource.Factory source = () -> new GrowingFile(file);
            player.stop();
            player.setMediaSource(new ProgressiveMediaSource.Factory(source)
                    .createMediaSource(new MediaItem.Builder().setUri(Uri.fromFile(file))
                            .setMimeType(MimeTypes.VIDEO_MP2T).build()));
            player.prepare();
        }
        player.play();
        status.setText("Gecikmeli izliyorsun. Canlıya dönmek için: Menü → Duraklat");
    }

    private void goLive() {
        endTimeshift();
        Channel c = current();
        if (c != null) {
            play(c);
        }
    }

    private void endTimeshift() {
        if (!shifting) {
            return;
        }
        shifting = false;
        shiftWriter = null;
        if (shiftDialog != null) {
            shiftDialog.dismiss();
            shiftDialog = null;
        }
        player.stop();
        new File(getCacheDir(), "duraklat.ts").delete();
    }

    // Yazilmakta olan dosyayi okur: sona gelince yeni veri bekler
    private class GrowingFile implements DataSource {
        private final File file;
        private RandomAccessFile reader;
        private Uri uri;

        GrowingFile(File file) {
            this.file = file;
        }

        @Override
        public void addTransferListener(TransferListener listener) {
        }

        @Override
        public long open(DataSpec spec) throws IOException {
            uri = spec.uri;
            reader = new RandomAccessFile(file, "r");
            reader.seek(spec.position);
            return C.LENGTH_UNSET;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (length == 0) {
                return 0;
            }
            while (true) {
                int count = reader.read(buffer, offset, length);
                if (count > 0) {
                    return count;
                }
                Thread writer = shiftWriter;
                if (writer == null || !writer.isAlive()) {
                    return C.RESULT_END_OF_INPUT;
                }
                try {
                    Thread.sleep(40);
                } catch (InterruptedException e) {
                    throw new InterruptedIOException();
                }
            }
        }

        @Override
        public Uri getUri() {
            return uri;
        }

        @Override
        public void close() throws IOException {
            uri = null;
            if (reader != null) {
                reader.close();
                reader = null;
            }
        }
    }

    // Sesle kanal arama
    private void voiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Kanal adını söyle");
        try {
            startActivityForResult(intent, REQUEST_VOICE);
        } catch (ActivityNotFoundException e) {
            toast("Bu cihazda sesle arama yok (Google uygulaması gerekli)");
        }
    }

    // "Show TV", "show hd" ve "SHOW" ayni sayilsin
    private static String spoken(String name) {
        String text = name.toLowerCase(TURKISH)
                .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
                .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
                .replaceAll("\\b(hd|kanalini|kanali|ac)\\b", " ")
                .replaceAll("[^a-z0-9]", "");
        return text.length() > 4 && text.endsWith("tv")
                ? text.substring(0, text.length() - 2) : text;
    }

    private void openSpoken(List<String> heard) {
        // Once birebir ad, sonra adin basi, en son icinde gecen
        for (int pass = 0; pass < 3; pass++) {
            for (String said : heard) {
                String wanted = spoken(said);
                if (wanted.length() < 2) {
                    continue;
                }
                for (Channel c : channels) {
                    String name = spoken(c.name);
                    if (c.type != 'S' && (pass == 0 ? name.equals(wanted)
                            : pass == 1 ? name.startsWith(wanted) : name.contains(wanted))) {
                        toast(c.name);
                        play(c);
                        return;
                    }
                }
            }
        }
        search.setText(heard.get(0));
        toast("Bulunamadı: " + heard.get(0));
    }

    // Ses dengeleme: kisik sesleri yukseltir, yuksek sesleri bastirir
    private boolean level(boolean on) {
        if (leveller != null) {
            leveller.release();
            leveller = null;
        }
        if (!on) {
            return true;
        }
        if (Build.VERSION.SDK_INT < 28) {
            return false;
        }
        try {
            DynamicsProcessing.Config config = new DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2, false, 0, true, 1, false, 0, true).build();
            DynamicsProcessing effect =
                    new DynamicsProcessing(0, player.getAudioSessionId(), config);
            effect.setMbcBandAllChannelsTo(0, new DynamicsProcessing.MbcBand(
                    true, 20000f, 10f, 200f, 4f, -30f, 6f, -60f, 1f, 0f, 10f));
            effect.setLimiterAllChannelsTo(new DynamicsProcessing.Limiter(
                    true, true, 0, 1f, 60f, 10f, -2f, 0f));
            effect.setEnabled(true);
            leveller = effect;
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void toggleLevel() {
        boolean on = !preferences().getBoolean("level", false);
        if (!level(on)) {
            toast("Bu cihaz ses dengelemeyi desteklemiyor");
            return;
        }
        preferences().edit().putBoolean("level", on).apply();
        toast(on ? "Ses dengeleme açık" : "Ses dengeleme kapalı");
    }

    private static String language(Format format, String fallback) {
        if (format.language == null || format.language.equals("und")) {
            return fallback;
        }
        String name = new Locale(format.language).getDisplayLanguage(TURKISH);
        return name.isEmpty() ? format.language : name;
    }

    // Yayindaki ses dilleri ve altyazilar
    private void chooseTrack() {
        List<String> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        int sounds = 0;
        int texts = 0;
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            boolean audio = group.getType() == C.TRACK_TYPE_AUDIO;
            if (!audio && group.getType() != C.TRACK_TYPE_TEXT) {
                continue;
            }
            for (int i = 0; i < group.length; i++) {
                if (!group.isTrackSupported(i)) {
                    continue;
                }
                int number = audio ? ++sounds : ++texts;
                Format format = group.getTrackFormat(i);
                String label = (audio ? "🔊 Ses: " : "💬 Altyazı: ")
                        + language(format, String.valueOf(number));
                items.add((group.isTrackSelected(i) ? "✔ " : "") + label);
                int track = i;
                actions.add(() -> player.setTrackSelectionParameters(
                        player.getTrackSelectionParameters().buildUpon()
                                .setTrackTypeDisabled(group.getType(), false)
                                .setOverrideForType(new TrackSelectionOverride(
                                        group.getMediaTrackGroup(), track))
                                .build()));
            }
        }
        if (texts > 0) {
            items.add("✖ Altyazıyı kapat");
            actions.add(() -> player.setTrackSelectionParameters(
                    player.getTrackSelectionParameters().buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()));
        }
        if (items.isEmpty()) {
            toast("Önce bir kanal aç");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(texts == 0 ? "Ses dili (bu yayında altyazı yok)"
                        : "Ses dili ve altyazı")
                .setItems(items.toArray(new String[0]),
                        (dialog, which) -> actions.get(which).run())
                .setNegativeButton("Kapat", null)
                .show();
    }

    private void scheduleRecording() {
        Reminder next = nextProgramme();
        if (next == null) {
            toast("Önce bir kanal aç ve program bilgisinin gelmesini bekle");
            return;
        }
        int[] minutes = {30, 60, 90, 120};
        String[] items = {"30 dakika", "60 dakika", "90 dakika", "120 dakika"};
        new AlertDialog.Builder(this)
                .setTitle("⏺ " + next.time + "  " + next.programme + ": kaç dakika?")
                .setItems(items, (dialog, which) -> {
                    next.minutes = minutes[which];
                    pendingRecord = next;
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("video/mp2t");
                    String day = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT)
                            .format(new Date(next.at));
                    intent.putExtra(Intent.EXTRA_TITLE,
                            next.channel.replaceAll("[^\\p{L}\\p{N}]+", "-") + "-" + day + ".ts");
                    startActivityForResult(intent, REQUEST_TIMED);
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void addTimed(Uri uri) {
        Reminder r = pendingRecord;
        pendingRecord = null;
        if (r == null) {
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException e) {
            // izin kalici olmayabilir; uygulama acikken yine yazilir
        }
        r.file = uri;
        reminders.add(r);
        toast(r.time + " için kayıt ayarlandı. Uygulamayı açık bırak.");
    }

    // Kayit iptal edilince secilen bos dosya kalmasin
    private void deleteEmpty(Uri uri) {
        try {
            DocumentsContract.deleteDocument(getContentResolver(), uri);
        } catch (IOException | RuntimeException e) {
            // dosya zaten yoksa yapilacak is yok
        }
    }

    private void startTimed(Reminder r) {
        Channel found = null;
        for (Channel c : channels) {
            if (c.key().equals(r.key)) {
                found = c;
                break;
            }
        }
        if (recording || found == null || !ready || scanning || isLocked(found)) {
            toast("Zamanlı kayıt başlayamadı: " + r.programme);
            return;
        }
        Channel channel = found;
        play(channel);
        // Kanal otursun diye kayit biraz sonra baslar
        handler.postDelayed(() -> {
            if (!channel.key().equals(currentKey)) {
                toast("Zamanlı kayıt başlayamadı: kanal değişti");
                return;
            }
            try {
                startRecording(r.file);
                if (recording) {
                    recordUntil = System.currentTimeMillis() + r.minutes * 60000L;
                }
            } catch (IOException | RuntimeException e) {
                toast("Zamanlı kayıt başlayamadı: dosya açılamadı");
            }
        }, 4000);
    }

    // O anki goruntuyu galeriye kaydeder
    private void takePhoto() {
        View video = playerView.getVideoSurfaceView();
        if ((currentKey == null && !playingFile) || !(video instanceof SurfaceView)
                || video.getWidth() == 0 || video.getHeight() == 0) {
            toast("Önce bir kanal aç");
            return;
        }
        Bitmap picture = Bitmap.createBitmap(
                video.getWidth(), video.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request((SurfaceView) video, picture, result -> {
                if (result == PixelCopy.SUCCESS) {
                    savePhoto(picture);
                } else {
                    toast("Fotoğraf alınamadı");
                }
            }, handler);
        } catch (IllegalArgumentException e) {
            toast("Fotoğraf alınamadı");
        }
    }

    private void savePhoto(Bitmap picture) {
        String name = "UyduTV-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT)
                .format(new Date()) + ".jpg";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/UyduTV");
                Uri uri = getContentResolver()
                        .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    throw new IOException("kayit yeri yok");
                }
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    picture.compress(Bitmap.CompressFormat.JPEG, 95, out);
                }
                toast("Fotoğraf galeriye kaydedildi (UyduTV)");
            } else {
                File file = new File(getExternalFilesDir(null), name);
                try (OutputStream out = new FileOutputStream(file)) {
                    picture.compress(Bitmap.CompressFormat.JPEG, 95, out);
                }
                toast("Fotoğraf kaydedildi: " + file.getAbsolutePath());
            }
        } catch (IOException | RuntimeException e) {
            toast("Fotoğraf kaydedilemedi");
        }
    }

    private void shareRecording(Uri uri) {
        if (recording) {
            toast("Önce kaydı durdur");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("video/mp2t");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.setClipData(ClipData.newRawUri("", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(intent, "Kaydı paylaş"));
        } catch (ActivityNotFoundException | SecurityException e) {
            toast("Paylaşılamadı");
        }
    }

    // Sesli canak ayari: sinyal guclendikce bip sesi siklasir
    private void showSignal() {
        if (!ready) {
            toast("Önce tuner'ı hazırla");
            return;
        }
        if (scanning) {
            toast("Arama sürüyor");
            return;
        }
        if (signalDialog != null && signalDialog.isShowing()) {
            return;
        }
        if (currentKey == null) {
            // acik kanal yoksa bilinen bir frekansa ayarlanir
            worker.execute(() -> tune(START_FREQUENCY, START_SYMBOL_RATE, true));
        }
        signal = -10000;
        bestSignal = -10000;
        beeps = true;
        Channel tuned = current();
        String where = tuned != null
                ? tuned.frequency + " " + tuned.polarization() + "  •  SR " + tuned.symbolRate
                : START_FREQUENCY + " H  •  SR " + START_SYMBOL_RATE;
        TextView big = label("...", 64, 0xFFFFFFFF);
        big.setTypeface(Typeface.DEFAULT_BOLD);
        big.setGravity(Gravity.CENTER);
        TextView grade = label("Ölçülüyor", 22, 0xFFFFFFFF);
        grade.setTypeface(Typeface.DEFAULT_BOLD);
        grade.setGravity(Gravity.CENTER);
        TextView detail = label(where, 15, 0xFFFFFFFF);
        detail.setGravity(Gravity.CENTER);
        TextView hint = label("Bip sıklaştıkça sinyal güçleniyor. En sık olduğu yerde sabitle.",
                13, 0xFFFFFFFF);
        hint.setGravity(Gravity.CENTER);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(16), dp(16), dp(16));
        panel.setBackgroundColor(0xFF263047);
        panel.addView(big);
        panel.addView(grade);
        QualityBar gauge = new QualityBar(this);
        LinearLayout.LayoutParams gaugeSize = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(22));
        gaugeSize.topMargin = dp(10);
        gaugeSize.bottomMargin = dp(10);
        panel.addView(gauge, gaugeSize);
        signalGauge = gauge;
        panel.addView(detail);
        panel.addView(hint);
        signalPanel = panel;
        signalBig = big;
        signalGrade = grade;
        signalDetail = detail;
        signalWhere = where;
        signalDialog = new AlertDialog.Builder(this)
                .setTitle("Sesli çanak ayarı")
                .setView(panel)
                .setPositiveButton("Kapat", null)
                .setNegativeButton("Sesi kapat", null)
                .create();
        signalDialog.setOnDismissListener(d -> stopSignal());
        signalDialog.show();
        // Sesi ac/kapa dugmesi pencereyi kapatmasin
        Button sound = signalDialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        sound.setOnClickListener(v -> {
            beeps = !beeps;
            sound.setText(beeps ? "Sesi kapat" : "Sesi aç");
        });
        tones = null;
        try {
            tones = new ToneGenerator(AudioManager.STREAM_MUSIC, 90);
        } catch (RuntimeException e) {
            toast("Bip sesi açılamadı, değeri ekrandan izle");
        }
        handler.post(measure);
        handler.post(beep);
    }

    private void stopSignal() {
        handler.removeCallbacks(measure);
        handler.removeCallbacks(beep);
        if (tones != null) {
            tones.release();
            tones = null;
        }
        signalDialog = null;
    }

    private final Runnable measure = new Runnable() {
        @Override
        public void run() {
            worker.execute(() -> {
                int value = readSignal();
                runOnUiThread(() -> {
                    if (signalDialog == null) {
                        return;
                    }
                    signal = value;
                    bestSignal = Math.max(bestSignal, value);
                    // zemin rengi: zayif kirmizi, orta turuncu, iyi yesil
                    int color = value <= -10000 || value < 700 ? 0xFFB71C1C
                            : value < 1000 ? 0xFFB26A00 : 0xFF1B5E20;
                    signalPanel.setBackgroundColor(color);
                    signalGauge.set(quality(value));
                    if (value <= -10000) {
                        signalBig.setText("---");
                        signalGrade.setText(value <= -20000 ? "Tuner'dan okunamadı"
                                : "SİNYAL YOK");
                    } else {
                        signalBig.setText(String.format(TURKISH, "%.1f dB", value / 100f));
                        signalGrade.setText((value < 700 ? "ZAYIF" : value < 1000 ? "ORTA" : "İYİ")
                                + "  •  %" + quality(value));
                    }
                    signalDetail.setText(bestSignal > -10000
                            ? signalWhere + String.format(TURKISH, "\nEn yüksek: %.1f dB",
                                    bestSignal / 100f) : signalWhere);
                    handler.removeCallbacks(measure);
                    handler.postDelayed(measure, 500);
                });
            });
        }
    };

    private final Runnable beep = new Runnable() {
        @Override
        public void run() {
            boolean locked = signal > -10000;
            if (beeps && tones != null) {
                tones.startTone(locked ? ToneGenerator.TONE_PROP_BEEP
                        : ToneGenerator.TONE_PROP_NACK, locked ? 80 : 200);
            }
            // 4 dB'de saniyede bir, 14 dB'de saniyede yedi bip
            int wait = locked ? Math.max(140, Math.min(1200, 1200 - (signal - 400))) : 2000;
            handler.postDelayed(this, wait);
        }
    };

    // Kanallarin frekanslarini sirayla dener, calismayanlari isaretler
    private void checkChannels() {
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            toast("Arama sürüyor");
            return;
        }
        Map<String, List<Channel>> groups = new LinkedHashMap<>();
        boolean vertical = verticalWorks();
        for (Channel c : channels) {
            if (c.vertical && !vertical) {
                continue;
            }
            String group = c.frequency + c.polarization() + c.symbolRate;
            if (!groups.containsKey(group)) {
                groups.put(group, new ArrayList<>());
            }
            groups.get(group).add(c);
        }
        if (groups.isEmpty()) {
            toast("Denenecek kanal yok");
            return;
        }

        scanning = true;
        stopRequested = false;
        stopRecording();
        playRequest++;
        player.stop();
        currentKey = null;
        refresh();
        int total = groups.size();

        worker.execute(() -> {
            Set<String> bad = new LinkedHashSet<>();
            Set<String> good = new LinkedHashSet<>();
            int index = 0;
            for (List<Channel> group : groups.values()) {
                if (stopRequested) {
                    break;
                }
                index++;
                Channel first = group.get(0);
                String progress = "Deneniyor " + index + "/" + total + " (" + first.frequency
                        + " " + first.polarization() + ")";
                runOnUiThread(() -> status.setText(progress));

                boolean locked = tune(first.frequency, first.symbolRate, !first.vertical);
                Set<Integer> onAir = new LinkedHashSet<>();
                if (locked) {
                    onAir = services(scan(5));
                }
                for (Channel c : group) {
                    // liste okunamadiysa sinyali olan frekans saglam sayilir
                    // radyo, sifreli ve numarasi henuz bilinmeyenlerde sinyal yeterli
                    boolean works = locked && (c.type != 0 || c.service == 0
                            || onAir.isEmpty() || onAir.contains(c.service));
                    (works ? good : bad).add(c.key());
                }
            }
            runOnUiThread(() -> {
                scanning = false;
                if (good.isEmpty() && !bad.isEmpty()) {
                    status.setText("Hiç sinyal alınamadı. Çanağı kontrol et; işaret konmadı.");
                    return;
                }
                Set<String> keys = dead();
                keys.removeAll(good);
                keys.addAll(bad);
                saveDead(keys);
                refresh();
                status.setText("Deneme bitti: " + good.size() + " çalışıyor, "
                        + bad.size() + " çalışmıyor.");
            });
        });
    }

    // Kopyalari tek tek dener, her kanaldan en iyisini birakir
    private void cleanCopies() {
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            toast("Arama sürüyor");
            return;
        }
        Set<String> out = new HashSet<>(hidden());
        Map<String, List<Channel>> names = new LinkedHashMap<>();
        for (Channel c : channels) {
            if (!out.contains(c.key())) {
                String name = c.type + "|" + copyName(c);
                if (!names.containsKey(name)) {
                    names.put(name, new ArrayList<>());
                }
                names.get(name).add(c);
            }
        }
        boolean vertical = verticalWorks();
        List<List<Channel>> doubles = new ArrayList<>();
        Map<String, List<Channel>> carriers = new LinkedHashMap<>();
        for (List<Channel> same : names.values()) {
            boolean testable = same.size() > 1;
            for (Channel c : same) {
                testable &= vertical || !c.vertical;
            }
            if (!testable) {
                continue;
            }
            doubles.add(same);
            for (Channel c : same) {
                String carrier = c.frequency + c.polarization() + c.symbolRate;
                if (!carriers.containsKey(carrier)) {
                    carriers.put(carrier, new ArrayList<>());
                }
                carriers.get(carrier).add(c);
            }
        }
        if (doubles.isEmpty()) {
            toast("Denenecek kopya kanal yok");
            return;
        }

        scanning = true;
        stopRequested = false;
        stopRecording();
        endTimeshift();
        playRequest++;
        player.stop();
        currentKey = null;
        refresh();
        int total = carriers.size();

        worker.execute(() -> {
            // Calisan kopyalarin puani: once HD, sonra sinyal gucu
            Map<Channel, Integer> scores = new HashMap<>();
            int index = 0;
            for (List<Channel> carrier : carriers.values()) {
                if (stopRequested) {
                    break;
                }
                Channel first = carrier.get(0);
                String progress = "Kopyalar deneniyor " + (++index) + "/" + total + " ("
                        + first.frequency + " " + first.polarization() + ")";
                runOnUiThread(() -> status.setText(progress));
                if (!tune(first.frequency, first.symbolRate, !first.vertical)) {
                    continue;
                }
                byte[] data = findServices(4);
                int strength = Math.max(0, snr());
                for (Channel c : carrier) {
                    if (c.type == 'S' || onCarrier(c, data)) {
                        boolean hd = c.name.toLowerCase(TURKISH).matches(".*\\bhd\\b.*");
                        scores.put(c, (hd ? 100000 : 0) + strength);
                    }
                }
            }
            runOnUiThread(() -> {
                scanning = false;
                if (stopRequested) {
                    status.setText("Temizlik durduruldu, hiçbir kanal silinmedi.");
                    return;
                }
                askClean(doubles, scores);
            });
        });
    }

    // Kanal bu yayinda gercekten var mi
    private static boolean onCarrier(Channel c, byte[] data) {
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length != 6 || !part[0].equals("C")) {
                continue;
            }
            if ((c.service != 0 && part[1].equals(String.valueOf(c.service)))
                    || (c.video != 0x1FFF && part[3].equals(String.valueOf(c.video)))
                    || (c.video == 0x1FFF && c.audio != 0x1FFF
                            && part[4].equals(String.valueOf(c.audio)))
                    || part[5].trim().equalsIgnoreCase(c.name)) {
                return true;
            }
        }
        return false;
    }

    private void askClean(List<List<Channel>> doubles, Map<Channel, Integer> scores) {
        List<Channel> remove = new ArrayList<>();
        Map<String, String> moved = new HashMap<>();
        Set<String> winners = new LinkedHashSet<>();
        int unsure = 0;
        int apart = 0;
        for (List<Channel> same : doubles) {
            List<Channel> order = new ArrayList<>(same);
            // En iyisi basta: calisanlar puanina gore
            Collections.sort(order, (a, b) -> Integer.compare(
                    scores.containsKey(b) ? scores.get(b) : -1,
                    scores.containsKey(a) ? scores.get(a) : -1));
            // Hicbiri calismadiysa sorun cekimde olabilir: dokunulmaz
            if (!scores.containsKey(order.get(0))) {
                unsure++;
                continue;
            }
            winners.add(order.get(0).key());
            // Yalniz ayni frekanstakiler silinir; digerleri ayri bolumde kalir
            List<Channel> kept = new ArrayList<>();
            for (Channel c : order) {
                Channel twin = null;
                for (Channel k : kept) {
                    if (k.vertical == c.vertical && Math.abs(k.frequency - c.frequency) <= 3) {
                        twin = k;
                        break;
                    }
                }
                if (twin == null) {
                    kept.add(c);
                } else {
                    remove.add(c);
                    moved.put(c.key(), twin.key());
                }
            }
            apart += kept.size() - 1;
        }
        // Calisan en iyi kopya ana listede gosterilsin
        preferences().edit().putString("best", String.join("\n", winners)).apply();
        refresh();
        String rest = apart + " kopya \"" + COPIES + "\" bölümünde kalacak."
                + (unsure > 0 ? "\n" + unsure + " kanalda çalışan kopya bulunamadı, "
                        + "onlara dokunulmadı." : "");
        if (remove.isEmpty()) {
            status.setText("Aynı frekansta kopya yok, silinen olmadı. " + rest);
            return;
        }
        status.setText("Deneme bitti.");
        confirm(remove.size() + " kopya aynı frekansta, silinecek.\n" + rest
                + "\n\nSilinsin mi?", () -> {
            preferences().edit().putString("beforeClean", channelText()).apply();
            // Silinen kopya favoriyse favorilik kalan kanala gecer
            List<String> liked = favorites();
            for (Map.Entry<String, String> entry : moved.entrySet()) {
                if (liked.contains(entry.getKey()) && !liked.contains(entry.getValue())) {
                    liked.add(entry.getValue());
                }
            }
            preferences().edit().putString("favorites", String.join("\n", liked)).apply();
            channels.removeAll(remove);
            save();
            refresh();
            status.setText(remove.size() + " kopya silindi, " + channels.size() + " kanal kaldı.");
        });
    }

    // Arama sonucundaki servis numaralari ("C|servis|...")
    private Set<Integer> services(byte[] data) {
        Set<Integer> found = new LinkedHashSet<>();
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length == 6 && part[0].equals("C")) {
                try {
                    found.add(Integer.parseInt(part[1]));
                } catch (NumberFormatException e) {
                    // bozuk satir atlanir
                }
            }
        }
        return found;
    }

    private Set<String> dead() {
        Set<String> keys = new LinkedHashSet<>();
        for (String key : preferences().getString("dead", "").split("\n")) {
            if (!key.isEmpty()) {
                keys.add(key);
            }
        }
        return keys;
    }

    private void saveDead(Set<String> keys) {
        preferences().edit().putString("dead", String.join("\n", keys)).apply();
    }

    private void chooseRecording() {
        Channel c = current();
        if (c == null) {
            toast("Önce bir kanal aç");
            return;
        }
        String time = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(new Date());
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("video/mp2t");
        intent.putExtra(Intent.EXTRA_TITLE,
                c.name.replaceAll("[^\\p{L}\\p{N}]+", "-") + "-" + time + ".ts");
        startActivityForResult(intent, REQUEST_RECORD);
    }

    private void startRecording(Uri uri) throws IOException {
        if (shifting) {
            toast("Önce canlı yayına dön");
            return;
        }
        if (recording || currentKey == null) {
            toast("Kayıt başlatılamadı: önce bir kanal aç");
            return;
        }
        OutputStream out = getContentResolver().openOutputStream(uri, "wt");
        if (out == null) {
            toast("Dosya açılamadı");
            return;
        }
        DatagramSocket socket;
        try {
            socket = new DatagramSocket(RECORD_PORT, InetAddress.getByName("127.0.0.1"));
            socket.setSoTimeout(500);
            socket.setReceiveBufferSize(4 * 1024 * 1024);
        } catch (IOException e) {
            out.close();
            toast("Kayıt başlatılamadı, biraz sonra tekrar dene");
            return;
        }
        recording = true;
        recordUntil = 0;
        rememberRecording(uri);
        toast("Kayıt başladı");
        new Thread(() -> {
            byte[] buffer = new byte[2048];
            String error = null;
            try (DatagramSocket in = socket; OutputStream file = out) {
                while (recording) {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    try {
                        in.receive(packet);
                    } catch (SocketTimeoutException e) {
                        continue;
                    }
                    file.write(buffer, 0, packet.getLength());
                }
            } catch (IOException e) {
                error = e.getMessage();
            }
            recording = false;
            String message = error == null ? "Kayıt kaydedildi" : "Kayıt hatası: " + error;
            handler.post(() -> toast(message));
        }).start();
    }

    // Kayitlarim: her satir "adres<TAB>ad", en yenisi basta
    private List<String> recordings() {
        List<String> lines = new ArrayList<>();
        for (String line : preferences().getString("recordings", "").split("\n")) {
            if (line.indexOf('\t') > 0) {
                lines.add(line);
            }
        }
        return lines;
    }

    private void saveRecordings(List<String> lines) {
        preferences().edit().putString("recordings", String.join("\n", lines)).apply();
    }

    private void rememberRecording(Uri uri) {
        // uygulama kapanip acilsa da dosya okunsun ve silinebilsin
        for (int flag : new int[] {Intent.FLAG_GRANT_READ_URI_PERMISSION,
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION}) {
            try {
                getContentResolver().takePersistableUriPermission(uri, flag);
            } catch (SecurityException e) {
                // izin kalici olmayabilir; bu acilista yine izlenir
            }
        }
        String name = null;
        try (Cursor cursor = getContentResolver().query(uri,
                new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(0);
            }
        } catch (RuntimeException e) {
            name = null;
        }
        if (name == null || name.isEmpty()) {
            name = "Kayıt";
        }
        List<String> lines = recordings();
        String start = uri.toString() + "\t";
        for (int i = lines.size() - 1; i >= 0; i--) {
            if (lines.get(i).startsWith(start)) {
                lines.remove(i);
            }
        }
        lines.add(0, start + name.replace('\n', ' ').replace('\t', ' '));
        saveRecordings(lines);
    }

    private void showRecordings() {
        List<String> lines = recordings();
        String[] names = new String[lines.size() + 1];
        for (int i = 0; i < lines.size(); i++) {
            names[i] = "📼  " + lines.get(i).substring(lines.get(i).indexOf('\t') + 1);
        }
        names[lines.size()] = "➕  Eski kayıt dosyası ekle";
        new AlertDialog.Builder(this)
                .setTitle(lines.isEmpty() ? "Kayıtlarım (henüz yok)" : "Kayıtlarım")
                .setItems(names, (dialog, which) -> {
                    if (which < lines.size()) {
                        recordingMenu(lines.get(which));
                    } else {
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("*/*");
                        startActivityForResult(intent, REQUEST_OLD_RECORD);
                    }
                })
                .setNegativeButton("Kapat", null)
                .show();
    }

    private void recordingMenu(String line) {
        int tab = line.indexOf('\t');
        Uri uri = Uri.parse(line.substring(0, tab));
        String name = line.substring(tab + 1);
        String[] items = {"İzle", "Dosyayı sil", "Yalnız listeden çıkar", "📤 Paylaş"};
        new AlertDialog.Builder(this)
                .setTitle(name)
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        playRecording(uri, name);
                    } else if (which == 1) {
                        confirm(name + " dosyası kalıcı olarak silinsin mi?", () -> {
                            if (recording) {
                                toast("Önce kaydı durdur");
                                return;
                            }
                            try {
                                if (DocumentsContract.deleteDocument(getContentResolver(), uri)) {
                                    forgetRecording(line);
                                    toast("Silindi");
                                } else {
                                    toast("Silinemedi");
                                }
                            } catch (IOException | RuntimeException e) {
                                toast("Silinemedi: dosya taşınmış ya da zaten silinmiş olabilir");
                            }
                        });
                    } else if (which == 2) {
                        forgetRecording(line);
                    } else {
                        shareRecording(uri);
                    }
                })
                .show();
    }

    private void forgetRecording(String line) {
        List<String> lines = recordings();
        lines.remove(line);
        saveRecordings(lines);
    }

    private void playRecording(Uri uri, String name) {
        if (recording) {
            toast("Önce kaydı durdur");
            return;
        }
        radioDemo = false;
        endTimeshift();
        playRequest++;
        player.stop();
        currentKey = null;
        playingFile = true;
        refresh();
        player.setMediaItem(new MediaItem.Builder().setUri(uri)
                .setMimeType(MimeTypes.VIDEO_MP2T).build());
        player.prepare();
        player.play();
        status.setText("Kayıt: " + name + "  •  sağa sola kaydır: 10 sn");
        setFullScreen(true);
    }

    private void stopRecording() {
        recording = false;
    }

    private void showSleep() {
        int[] minutes = {0, 15, 30, 60, 90};
        String[] items = {"Kapalı", "15 dakika", "30 dakika", "60 dakika", "90 dakika"};
        String title = sleepAt > 0 ? "Kapanmaya "
                + Math.max(1, (sleepAt - System.currentTimeMillis() + 59999) / 60000) + " dakika"
                : "Uyku zamanlayıcı";
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(items, (dialog, which) -> {
                    handler.removeCallbacks(sleep);
                    sleepAt = 0;
                    if (minutes[which] > 0) {
                        long wait = minutes[which] * 60000L;
                        sleepAt = System.currentTimeMillis() + wait;
                        handler.postDelayed(sleep, wait);
                        toast(items[which] + " sonra kapanacak");
                    }
                })
                .show();
    }

    private final Runnable sleep = () -> {
        sleepAt = 0;
        recording = false;
        playRequest++;
        player.stop();
        currentKey = null;
        finish();
    };

    private final Runnable hideBar = () -> bar.setVisibility(View.GONE);

    private void barButton(String text, Runnable action) {
        Button button = styledButton(text);
        button.setTextSize(19);
        // Kumandanin yon tuslari bu dugmelere takilmasin
        button.setFocusable(false);
        button.setPadding(0, dp(8), 0, dp(8));
        button.setOnClickListener(v -> {
            showBar();
            action.run();
        });
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        size.leftMargin = dp(3);
        size.rightMargin = dp(3);
        bar.addView(button, size);
    }

    // Dugmeler dort saniye sonra kaybolur
    private void showBar() {
        if (!fullScreen || inPip) {
            return;
        }
        bar.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideBar);
        handler.postDelayed(hideBar, 4000);
        if (current() != null) {
            showBanner(current());
        }
    }

    private void volume(int direction) {
        AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
    }

    // Radyo ekrani, 5 gorunum. Cizimler sus icindir, sesi olcmez.
    // Yalnizca "Gorunum" dugmesine dokunmayi alir; kalani goruntuye gecer.
    private class RadioScreen extends View {
        private static final int STYLES = 5;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private Canvas canvas;

        RadioScreen() {
            super(MainActivity.this);
        }

        private boolean onButton(float x, float y) {
            return x > getWidth() - dp(148) && y < dp(52);
        }

        private boolean visibleNow() {
            Channel c = current();
            return radioDemo || (c != null && c.type == 'R');
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (!visibleNow()) {
                return false;
            }
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                return radioDemo || onButton(event.getX(), event.getY());
            }
            if (event.getAction() == MotionEvent.ACTION_UP) {
                if (onButton(event.getX(), event.getY())) {
                    nextRadioStyle();
                } else if (radioDemo) {
                    // denemede baska yere dokununca kapanir
                    radioDemo = false;
                    setFullScreen(false);
                }
                invalidate();
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas target) {
            super.onDraw(target);
            if (!visibleNow()) {
                // radyo acilmis mi diye ara sira bak
                postInvalidateDelayed(300);
                return;
            }
            String name = radioDemo ? "Deneme Radyo" : current().name;
            canvas = target;
            boolean playing = radioDemo || player.isPlaying();
            double time = playing ? System.currentTimeMillis() / 1000.0 : 0;
            int style = preferences().getInt("radio", 3) % STYLES;
            float width = getWidth();
            float height = getHeight();

            int[] background = {0xFF0B1020, 0xFF0B1020, 0xFF1C1410, 0xFF05060F, 0xFF111827};
            fill(background[style]);
            canvas.drawRect(0, 0, width, height, paint);

            // butun cizimler 360 x 240 olcusunde, ekrana sigacak kadar buyur
            float zoom = Math.min(width / 360f, height / 240f);
            canvas.save();
            canvas.translate((width - 360 * zoom) / 2f, (height - 240 * zoom) / 2f);
            canvas.scale(zoom, zoom);
            String state = radioDemo ? "DENEME  •  kapatmak için dokun"
                    : playing ? "RADYO  •  YAYINDA" : "RADYO";
            if (style == 0) {
                bars(name, state, time);
            } else if (style == 1) {
                record(name, state, time);
            } else if (style == 2) {
                dial(name, state, time);
            } else if (style == 3) {
                neon(name, state, time);
            } else {
                cassette(name, state, time);
            }
            canvas.restore();

            fill(0x66000000);
            rect.set(width - dp(140), dp(8), width - dp(8), dp(44));
            canvas.drawRoundRect(rect, dp(18), dp(18), paint);
            text("🎨 Görünüm " + "ABCDE".charAt(style), width - dp(74), dp(31),
                    dp(13), Color.WHITE, dp(120));
            postInvalidateDelayed(playing ? 60 : 300);
        }

        private void fill(int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
        }

        private void stroke(int color, float thickness) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(thickness);
            paint.setColor(color);
        }

        // uzun yazi verilen genislige sigacak kadar kuculur
        private void text(String value, float x, float y, float size, int color, float most) {
            fill(color);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size);
            float wide = paint.measureText(value);
            if (wide > most) {
                paint.setTextSize(size * most / wide);
            }
            canvas.drawText(value, x, y, paint);
        }

        private float swing(double time, int i) {
            return (float) Math.abs(Math.sin(time * (2 + i % 5) + i * 0.8));
        }

        // A: cubuklar
        private void bars(String name, String state, double time) {
            float beat = (float) Math.abs(Math.sin(time * 2.4));
            fill(0x3322D3EE);
            canvas.drawCircle(180, 70, 46 + 8 * beat, paint);
            fill(0xFF8E24AA);
            canvas.drawCircle(180, 70, 40, paint);
            text("📻", 180, 84, 40, Color.WHITE, 70);
            text(name, 180, 150, 22, Color.WHITE, 340);
            text(state, 180, 170, 12, 0xFF9CA3AF, 340);
            for (int i = 0; i < 21; i++) {
                float left = 36 + i * 14;
                fill(i % 2 == 0 ? 0xFF22D3EE : 0xFFEC4899);
                canvas.drawRect(left, 232 - 6 - 40 * swing(time, i), left + 9, 232, paint);
            }
        }

        // B: donen plak
        private void record(String name, String state, double time) {
            canvas.save();
            canvas.rotate((float) (time * 90 % 360), 180, 100);
            fill(0xFF1F2937);
            canvas.drawCircle(180, 100, 80, paint);
            stroke(0xFF374151, 1.5f);
            for (int r = 40; r <= 70; r += 10) {
                canvas.drawCircle(180, 100, r, paint);
            }
            fill(0xFFEC4899);
            canvas.drawCircle(180, 100, 28, paint);
            fill(Color.WHITE);
            canvas.drawCircle(180, 81, 4, paint);
            fill(0xFF0B1020);
            canvas.drawCircle(180, 100, 4, paint);
            canvas.restore();
            text(name, 180, 210, 22, Color.WHITE, 340);
            text(state, 180, 230, 12, 0xFF9CA3AF, 340);
        }

        // C: klasik radyo kadrani
        private void dial(String name, String state, double time) {
            fill(0xFFF5E6C8);
            rect.set(30, 20, 330, 90);
            canvas.drawRoundRect(rect, 10, 10, paint);
            stroke(0xFF5C4326, 2);
            for (int i = 0; i < 12; i++) {
                float x = 48 + i * 24;
                canvas.drawLine(x, 68, x, i % 2 == 0 ? 82 : 76, paint);
            }
            for (int i = 0; i < 6; i++) {
                text(String.valueOf(88 + i * 4), 48 + i * 48, 52, 12, 0xFF5C4326, 40);
            }
            fill(0xFFDC2626);
            canvas.drawRect(214, 26, 218, 84, paint);
            float high = (float) Math.sin(time * 5) * 30;
            path.reset();
            path.moveTo(30, 135);
            for (int i = 0; i < 10; i++) {
                float x = 30 + i * 30;
                path.quadTo(x + 15, 135 + (i % 2 == 0 ? -high : high), x + 30, 135);
            }
            stroke(0xFFF59E0B, 3);
            canvas.drawPath(path, paint);
            text(name, 180, 200, 22, Color.WHITE, 340);
            text(state, 180, 222, 12, 0xFFD6C3A0, 340);
        }

        // D: neon halka
        private void neon(String name, String state, double time) {
            for (int i = 0; i < 48; i++) {
                double angle = i / 48.0 * 2 * Math.PI;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                float end = 58 + 30 * swing(time, i);
                stroke(i % 2 == 0 ? 0xFF22D3EE : 0xFFEC4899, 3.5f);
                canvas.drawLine(180 + 54 * cos, 98 + 54 * sin,
                        180 + end * cos, 98 + end * sin, paint);
            }
            stroke(0xFF22D3EE, 3);
            canvas.drawCircle(180, 98, 44, paint);
            path.reset();
            path.moveTo(168, 78);
            path.lineTo(168, 118);
            path.lineTo(200, 98);
            path.close();
            fill(Color.WHITE);
            canvas.drawPath(path, paint);
            text(name, 180, 208, 22, Color.WHITE, 340);
            text(state, 180, 230, 12, 0xFF9CA3AF, 340);
        }

        // E: makaralari donen kaset
        private void cassette(String name, String state, double time) {
            fill(0xFFEC4899);
            rect.set(60, 20, 300, 180);
            canvas.drawRoundRect(rect, 12, 12, paint);
            fill(0xFFFDF2F8);
            rect.set(78, 36, 282, 136);
            canvas.drawRoundRect(rect, 8, 8, paint);
            text(name, 180, 60, 17, 0xFF831843, 190);
            fill(0xFF1F2937);
            rect.set(102, 72, 258, 124);
            canvas.drawRoundRect(rect, 26, 26, paint);
            reel(130, 98, time);
            reel(230, 98, time);
            path.reset();
            path.moveTo(110, 180);
            path.lineTo(126, 148);
            path.lineTo(234, 148);
            path.lineTo(250, 180);
            path.close();
            fill(0xFF9D174D);
            canvas.drawPath(path, paint);
            text(state, 180, 214, 13, 0xFF9CA3AF, 340);
        }

        private void reel(float x, float y, double time) {
            stroke(Color.WHITE, 4);
            canvas.drawCircle(x, y, 16, paint);
            for (int i = 0; i < 6; i++) {
                double angle = time * 3 + i * Math.PI / 3;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                canvas.drawLine(x + 6 * cos, y + 6 * sin, x + 15 * cos, y + 15 * sin, paint);
            }
        }
    }

    private void tryRadioScreen() {
        radioDemo = !radioDemo;
        setFullScreen(radioDemo);
    }

    private void nextRadioStyle() {
        int style = (preferences().getInt("radio", 3) + 1) % RadioScreen.STYLES;
        preferences().edit().putInt("radio", style).apply();
        toast("Radyo görünümü: " + "ABCDE".charAt(style));
    }

    private final Runnable hideBanner = () -> banner.setVisibility(View.GONE);

    private void showBanner(Channel c) {
        if (!fullScreen || inPip) {
            return;
        }
        banner.removeAllViews();
        LinearLayout.LayoutParams badgeSize = new LinearLayout.LayoutParams(dp(64), dp(64));
        badgeSize.rightMargin = dp(16);
        banner.addView(badge(c.name), badgeSize);
        TextView name = label((channels.indexOf(c) + 1) + ".  " + c.name, 24, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(name);
        texts.addView(label(c.frequency + " " + c.polarization() + "  •  SR "
                + c.symbolRate + "  •  " + categoryOf(c.name), 15, MUTED));
        signalLine = label("", 16, TEXT);
        signalLine.setTypeface(Typeface.DEFAULT_BOLD);
        texts.addView(signalLine);
        signalBar = new QualityBar(this);
        LinearLayout.LayoutParams barSize = new LinearLayout.LayoutParams(dp(260), dp(14));
        barSize.topMargin = dp(4);
        barSize.bottomMargin = dp(4);
        texts.addView(signalBar, barSize);
        showQuality(snr());
        String programme = c.key().equals(currentKey) ? programme() : "";
        if (!programme.isEmpty()) {
            texts.addView(label(programme, 16, TEXT));
        }
        // Kalan genisligi yazilar kaplar; boylece alt satirlar kesilmez
        banner.addView(texts, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        banner.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideBanner);
        if (!bannerStays) {
            handler.postDelayed(hideBanner, 8000);
        }
    }

    // Kalite yuzdesi dB degerinden hesaplanir (16 dB ve ustu %100)
    private static int quality(int snr) {
        return snr <= -10000 ? 0 : Math.max(0, Math.min(100, Math.round(snr / 16f)));
    }

    private void showQuality(int snr) {
        signalLine.setText(snr <= -10000 ? "Sinyal ölçülüyor..."
                : String.format(TURKISH, "Kalite %%%d  •  %.1f dB", quality(snr), snr / 100f));
        signalBar.set(quality(snr));
    }

    // Kirmizidan yesile giden kalite cubugu
    private static class QualityBar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int percent;

        QualityBar(Context context) {
            super(context);
        }

        void set(int value) {
            percent = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float width = getWidth();
            float height = getHeight();
            float round = height / 2;
            paint.setShader(null);
            paint.setColor(0xFF222A44);
            canvas.drawRoundRect(new RectF(0, 0, width, height), round, round, paint);
            if (percent > 0) {
                paint.setColor(0xFFFFFFFF);
                paint.setShader(new LinearGradient(0, 0, width, 0,
                        new int[] {0xFFE53935, 0xFFFDD835, 0xFF43A047}, null,
                        Shader.TileMode.CLAMP));
                canvas.drawRoundRect(new RectF(0, 0, Math.max(height, width * percent / 100f),
                        height), round, round, paint);
            }
        }
    }

    // Kanal bilgisi ve canli sinyal ekranda kalsin / gizlensin
    private void toggleBanner() {
        bannerStays = !bannerStays;
        Channel c = current();
        if (bannerStays && c != null) {
            showBanner(c);
        } else {
            handler.removeCallbacks(hideBanner);
            banner.setVisibility(View.GONE);
        }
    }

    // Son izlenen kanali acar
    private void playLast() {
        String last = preferences().getString("last", "");
        for (Channel c : channels) {
            if (c.key().equals(last)) {
                play(c);
                return;
            }
        }
    }

    private void playPrevious() {
        for (Channel c : channels) {
            if (c.key().equals(previousKey)) {
                play(c);
                return;
            }
        }
        toast("Önce iki farklı kanal aç");
    }

    private void applySize(int size) {
        int mode = size == 1 ? AspectRatioFrameLayout.RESIZE_MODE_FILL
                : size == 2 ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                : AspectRatioFrameLayout.RESIZE_MODE_FIT;
        playerView.setResizeMode(mode);
    }

    private void setSize(int size) {
        preferences().edit().putInt("size", size).apply();
        applySize(size);
        toast("Görüntü: " + SIZES[size]);
    }

    private void nextSize() {
        setSize((preferences().getInt("size", 0) + 1) % SIZES.length);
    }

    private void chooseSize() {
        new AlertDialog.Builder(this)
                .setTitle("Görüntü boyutu")
                .setItems(SIZES, (dialog, which) -> setSize(which))
                .show();
    }

    private void brightness(float change) {
        WindowManager.LayoutParams window = getWindow().getAttributes();
        float now = window.screenBrightness;
        if (now < 0) {
            // henuz degistirilmediyse telefonun ayarindan basla
            now = Settings.System.getInt(getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS, 128) / 255f;
        }
        window.screenBrightness = Math.max(0.02f, Math.min(1f, now + change));
        getWindow().setAttributes(window);
        toast("Parlaklık %" + Math.round(window.screenBrightness * 100));
    }

    // Kucuk pencere (resim icinde resim)
    private void smallWindow() {
        if (currentKey == null) {
            toast("Önce bir kanal aç");
            return;
        }
        try {
            enterPictureInPictureMode(new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational(16, 9))
                    .build());
        } catch (IllegalStateException | IllegalArgumentException e) {
            toast("Bu cihazda küçük pencere açılamıyor");
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Yayin oynarken ana ekrana gecilirse kucuk pencere acilir
        if (currentKey != null && player.isPlaying()) {
            smallWindow();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean small, Configuration config) {
        super.onPictureInPictureModeChanged(small, config);
        inPip = small;
        controls.setVisibility(small || fullScreen ? View.GONE : View.VISIBLE);
        bar.setVisibility(View.GONE);
        banner.setVisibility(View.GONE);
        // pencere kapatildiysa yayin arkada calmaya devam etmesin
        if (!small && !started) {
            stopPlayback();
        }
    }

    private void stopPlayback() {
        if (currentKey == null || resumeOnStart) {
            return;
        }
        resumeOnStart = true;
        endTimeshift();
        playRequest++;
        player.stop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (resumeOnStart) {
            resumeOnStart = false;
            Channel c = current();
            if (c != null) {
                play(c);
            }
        }
    }

    @Override
    protected void onStop() {
        started = false;
        if (inPip) {
            if (playingFile && currentKey == null) {
                player.pause();
            }
            stopPlayback();
        }
        super.onStop();
    }

    // Cocuk kilidi
    private String pin() {
        return preferences().getString("pin", "");
    }

    private List<String> locked() {
        List<String> keys = new ArrayList<>();
        for (String key : preferences().getString("locked", "").split("\n")) {
            if (!key.isEmpty()) {
                keys.add(key);
            }
        }
        return keys;
    }

    private void saveLocked(List<String> keys) {
        preferences().edit().putString("locked", String.join("\n", keys)).apply();
    }

    private boolean isLocked(Channel c) {
        return !pin().isEmpty() && locked().contains(c.key());
    }

    private void toggleLock(Channel c) {
        if (pin().isEmpty()) {
            newPin(() -> toggleLock(c));
            return;
        }
        askPin("Kilit şifresi:", () -> {
            List<String> keys = locked();
            if (keys.remove(c.key())) {
                toast(c.name + ": kilit açıldı");
            } else {
                keys.add(c.key());
                toast(c.name + " kilitlendi");
            }
            saveLocked(keys);
            unlockedKey = null;
            refresh();
        });
    }

    private void changePin() {
        if (pin().isEmpty()) {
            newPin(() -> { });
        } else {
            askPin("Eski şifre:", () -> newPin(() -> { }));
        }
    }

    private void newPin(Runnable then) {
        pinInput("Yeni şifre (4 rakam)", text -> {
            if (!text.matches("[0-9]{4}")) {
                toast("Şifre 4 rakam olmalı");
                return;
            }
            preferences().edit().putString("pin", text).apply();
            toast("Şifre kaydedildi");
            refresh();
            then.run();
        });
    }

    private void askPin(String title, Runnable then) {
        pinInput(title, text -> {
            if (text.equals(pin())) {
                then.run();
            } else {
                toast("Yanlış şifre");
            }
        });
    }

    private void pinInput(String title, TextResult result) {
        if (pinDialog != null && pinDialog.isShowing()) {
            pinDialog.dismiss();
        }
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pinDialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(input)
                .setPositiveButton("Tamam",
                        (dialog, which) -> result.accept(input.getText().toString()))
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    // Yedekteki kilitler eklenir, var olan kilitler kalkmaz
    private void restoreLocks(String text) {
        List<String> keys = locked();
        for (String line : text.split("\n")) {
            if (line.startsWith(LOCK_LINE)) {
                String key = line.substring(LOCK_LINE.length()).trim();
                if (!keys.contains(key)) {
                    keys.add(key);
                }
            }
        }
        saveLocked(keys);
    }

    // Logolar yedek dosyasina yazi olarak eklenir
    private int backupLogos(OutputStream out) throws IOException {
        File[] files = getFilesDir().listFiles();
        int count = 0;
        if (files == null) {
            return count;
        }
        for (File file : files) {
            if (!file.getName().matches("logo-[0-9a-f_]+\\.png")) {
                continue;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = new FileInputStream(file)) {
                byte[] buffer = new byte[4096];
                int length;
                while ((length = in.read(buffer)) > 0) {
                    bytes.write(buffer, 0, length);
                }
            }
            String line = LOGO_LINE + file.getName() + "="
                    + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP) + "\n";
            out.write(line.getBytes(StandardCharsets.UTF_8));
            count++;
        }
        return count;
    }

    private int restoreLogos(String text) throws IOException {
        int count = 0;
        for (String line : text.split("\n")) {
            if (!line.startsWith(LOGO_LINE)) {
                continue;
            }
            String[] part = line.substring(LOGO_LINE.length()).trim().split("=", 2);
            // dosya adi beklenen bicimde degilse atla
            if (part.length < 2 || !part[0].matches("logo-[0-9a-f_]+\\.png")) {
                continue;
            }
            byte[] data;
            try {
                data = Base64.decode(part[1], Base64.NO_WRAP);
            } catch (IllegalArgumentException e) {
                continue;
            }
            try (OutputStream out = new FileOutputStream(new File(getFilesDir(), part[0]))) {
                out.write(data);
            }
            count++;
        }
        logos.clear();
        return count;
    }

    // "TRT 1 HD" ve "TRT 1" ayni sayilsin diye sade ad
    private String plain(String name) {
        String upper = name.toUpperCase(TURKISH).replace('Ç', 'C').replace('Ğ', 'G')
                .replace('İ', 'I').replace('Ö', 'O').replace('Ş', 'S').replace('Ü', 'U')
                .replace('Â', 'A').replace('Î', 'I').replace('Û', 'U');
        StringBuilder result = new StringBuilder();
        StringBuilder every = new StringBuilder();
        for (String word : upper.split("[^\\p{L}\\p{N}]+")) {
            every.append(word);
            if (!word.equals("HD") && !word.equals("SD") && !word.equals("4K")
                    && !word.equals("TV")) {
                result.append(word);
            }
        }
        return result.length() == 0 ? every.toString() : result.toString();
    }

    private String categoryOf(String name) {
        String key = plain(name);
        for (String[] group : CATEGORIES) {
            if (group[1].contains("," + key + ",")) {
                return group[0];
            }
        }
        // Listede olmayan kanal adindaki kelimeye gore ayrilir
        if (key.contains("HABER") || key.contains("NEWS")) {
            return "Haber";
        }
        if (key.contains("SPOR")) {
            return "Spor";
        }
        if (key.contains("COCUK") || key.contains("KIDS")) {
            return "Çocuk";
        }
        if (key.contains("MUZIK") || key.contains("MUSIC")) {
            return "Müzik";
        }
        if (key.contains("BELGESEL")) {
            return "Belgesel";
        }
        return OTHER;
    }

    private boolean inCategory(Channel c) {
        if (category.equals(HIDDEN)) {
            return isHidden(c);
        }
        if (isHidden(c)) {
            return false;
        }
        if (category.equals(COPIES)) {
            return copies.contains(c);
        }
        // Kopyalar favori, son izlenen ve calismayan disindaki listelerde gizli
        if (copies.contains(c) && !category.equals(FAVORITES) && !category.equals(RECENT)
                && !category.equals(DEAD)
                && !(category.equals(ALL) && search.getText().length() > 0)) {
            return false;
        }
        if (category.equals(ALL)) {
            // aramada radyo ve sifreliler de bulunur
            return c.type == 0 || search.getText().length() > 0;
        }
        if (category.equals(DEAD)) {
            return dead().contains(c.key());
        }
        if (category.equals(FAVORITES)) {
            return isFavorite(c);
        }
        if (category.equals(RECENT)) {
            return recent().contains(c.key());
        }
        if (category.equals(RADIO)) {
            return c.type == 'R';
        }
        if (category.equals(CODED)) {
            return c.type == 'S';
        }
        if (c.type != 0) {
            return false;
        }
        return categoryOf(c.name).equals(category);
    }

    // "TRT 1 HD" ile "TRT1" ayni kanal sayilir
    private static String copyName(Channel c) {
        return c.name.toLowerCase(TURKISH).replaceAll("\\bhd\\b", "")
                .replaceAll("[^\\p{L}\\p{N}+]", "");
    }

    // Her kanaldan biri gorunur: favori, calisan, denemede en iyi, HD, ustteki
    private void findCopies() {
        copies.clear();
        if (!preferences().getBoolean("copies", true)) {
            return;
        }
        List<String> liked = favorites();
        Set<String> broken = new HashSet<>(dead());
        Set<String> out = new HashSet<>(hidden());
        Set<String> winners = new HashSet<>(
                Arrays.asList(preferences().getString("best", "").split("\n")));
        Map<String, Channel> best = new HashMap<>();
        Map<String, Integer> scores = new HashMap<>();
        for (Channel c : channels) {
            if (out.contains(c.key())) {
                continue;
            }
            String name = c.type + "|" + copyName(c);
            int score = (liked.contains(c.key()) ? 8 : 0)
                    + (broken.contains(c.key()) ? 0 : 4)
                    + (winners.contains(c.key()) ? 2 : 0)
                    + (c.name.toLowerCase(TURKISH).matches(".*\\bhd\\b.*") ? 1 : 0);
            Channel kept = best.get(name);
            if (kept == null) {
                best.put(name, c);
                scores.put(name, score);
            } else if (score > scores.get(name)) {
                copies.add(kept);
                best.put(name, c);
                scores.put(name, score);
            } else {
                copies.add(c);
            }
        }
    }

    private void toggleCopies() {
        boolean on = !preferences().getBoolean("copies", true);
        preferences().edit().putBoolean("copies", on).apply();
        refresh();
        toast(on ? "Aynı kanallar ayrıldı: " + copies.size() + " kopya"
                : "Bütün kanallar ana listede");
    }

    // Kategori sekmeleri; secili olan turuncu
    private void buildTabs() {
        List<String> names = new ArrayList<>();
        names.add(ALL);
        names.add(FAVORITES);
        names.add(RECENT);
        names.add(DEAD);
        names.add(COPIES);
        names.add(CODED);
        for (String[] group : CATEGORIES) {
            names.add(group[0]);
        }
        names.add(OTHER);
        names.add(RADIO);
        names.add(HIDDEN);
        tabs.removeAllViews();
        for (String name : names) {
            Button tab = styledButton(name);
            tab.setTextSize(14);
            paintTab(tab, name.equals(category));
            tab.setOnClickListener(v -> {
                category = name;
                for (int i = 0; i < names.size(); i++) {
                    Button other = (Button) tabs.getChildAt(i);
                    paintTab(other, names.get(i).equals(category));
                }
                refresh();
            });
            tabs.addView(tab, spaced());
        }
    }

    private void paintTab(Button tab, boolean chosen) {
        // Kumandayla uzerine gelinen secili sekme beyaz cerceve alir
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_focused},
                box(chosen ? ACCENT : SURFACE, chosen ? TEXT : ACCENT, 3));
        states.addState(new int[] {}, box(chosen ? ACCENT : SURFACE, ACCENT, 0));
        tab.setBackground(states);
        tab.setTextColor(chosen ? BACKGROUND : TEXT);
    }

    // Son acilan 20 kanal, en yenisi basta
    private List<String> recent() {
        List<String> keys = new ArrayList<>();
        for (String key : preferences().getString("recent", "").split("\n")) {
            if (!key.isEmpty()) {
                keys.add(key);
            }
        }
        return keys;
    }

    private void addRecent(String key) {
        List<String> keys = recent();
        keys.remove(key);
        keys.add(0, key);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < keys.size() && i < 20; i++) {
            text.append(keys.get(i)).append('\n');
        }
        preferences().edit().putString("recent", text.toString()).apply();
        if (category.equals(RECENT)) {
            refresh();
        }
    }

    // Son izlenen sekmesi acilma sirasinda, digerlerinde favoriler basta
    private void orderShown() {
        boolean byTime = category.equals(RECENT);
        if (!byTime && !preferences().getBoolean("favFirst", true)) {
            return;
        }
        List<String> order = byTime ? recent() : favorites();
        Collections.sort(shown, (a, b) -> {
            if (byTime) {
                return Integer.compare(order.indexOf(a.key()), order.indexOf(b.key()));
            }
            return Boolean.compare(!order.contains(a.key()), !order.contains(b.key()));
        });
    }

    private void toggleBigText() {
        boolean on = !preferences().getBoolean("big", false);
        preferences().edit().putBoolean("big", on).apply();
        refresh();
        toast(on ? "Büyük yazı açık" : "Büyük yazı kapalı");
    }

    private void toggleFavoritesFirst() {
        boolean on = !preferences().getBoolean("favFirst", true);
        preferences().edit().putBoolean("favFirst", on).apply();
        refresh();
        toast(on ? "Favoriler listenin başında" : "Favoriler kendi sırasında");
    }

    private List<String> hidden() {
        List<String> keys = new ArrayList<>();
        for (String key : preferences().getString("hidden", "").split("\n")) {
            if (!key.isEmpty()) {
                keys.add(key);
            }
        }
        return keys;
    }

    private boolean isHidden(Channel c) {
        return hidden().contains(c.key());
    }

    private void saveHidden(List<String> keys) {
        StringBuilder text = new StringBuilder();
        for (String key : keys) {
            text.append(key).append('\n');
        }
        preferences().edit().putString("hidden", text.toString()).apply();
    }

    private void toggleHidden(Channel c) {
        List<String> keys = hidden();
        boolean shownAgain = keys.remove(c.key());
        if (!shownAgain) {
            keys.add(c.key());
        }
        saveHidden(keys);
        refresh();
        toast(c.name + (shownAgain ? " tekrar listede" : " gizlendi  •  🙈 Gizli sekmesinde"));
    }

    private void restoreHidden(String text) {
        List<String> keys = hidden();
        for (String line : text.split("\n")) {
            if (line.startsWith(HIDDEN_LINE)) {
                String key = line.substring(HIDDEN_LINE.length()).trim();
                if (!keys.contains(key)) {
                    keys.add(key);
                }
            }
        }
        saveHidden(keys);
    }

    private List<String> favorites() {
        List<String> keys = new ArrayList<>();
        for (String key : preferences().getString("favorites", "").split("\n")) {
            if (!key.isEmpty()) {
                keys.add(key);
            }
        }
        return keys;
    }

    private void saveFavorites(List<String> keys) {
        StringBuilder text = new StringBuilder();
        for (String key : keys) {
            text.append(key).append('\n');
        }
        preferences().edit().putString("favorites", text.toString()).apply();
    }

    private boolean isFavorite(Channel c) {
        return favorites().contains(c.key());
    }

    private void toggleFavorite(Channel c) {
        List<String> keys = favorites();
        boolean removed = keys.remove(c.key());
        if (!removed) {
            keys.add(c.key());
        }
        saveFavorites(keys);
        refresh();
        toast(c.name + (removed ? " favorilerden çıktı" : " favorilere eklendi"));
    }

    private void restoreFavorites(String text) {
        List<String> keys = favorites();
        for (String line : text.split("\n")) {
            if (line.startsWith(FAVORITE_LINE)) {
                String key = line.substring(FAVORITE_LINE.length()).trim();
                if (!keys.contains(key)) {
                    keys.add(key);
                }
            }
        }
        saveFavorites(keys);
        refresh();
    }

    private int nationalRank(String name) {
        String key = plain(name);
        for (int i = 0; i < NATIONAL.length; i++) {
            if (NATIONAL[i].equals(key)) {
                return i;
            }
        }
        return NATIONAL.length;
    }

    private Channel current() {
        for (Channel c : channels) {
            if (c.key().equals(currentKey)) {
                return c;
            }
        }
        return null;
    }

    private void start() {
        if (connection != null) {
            status.setText(ready ? "Tuner zaten hazır." : "Tuner zaten açıldı. Tekrar denemek için uygulamayı tamamen kapat.");
            return;
        }

        UsbDevice tuner = null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (device.getVendorId() == VENDOR_ID && device.getProductId() == PRODUCT_ID) {
                tuner = device;
            }
        }

        if (tuner == null) {
            status.setText("Tuner görünmüyor. 12V adaptörü ve OTG'yi kontrol et.");
            return;
        }

        if (!usbManager.hasPermission(tuner)) {
            Intent intent = new Intent(ACTION_USB).setPackage(getPackageName());
            int flags = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
            usbManager.requestPermission(tuner,
                    PendingIntent.getBroadcast(this, 0, intent, flags));
            status.setText("İzin isteniyor...");
            return;
        }

        try {
            copyFirmware("hiremco-it9303.fw");
            copyFirmware("hiremco-avl62x1.fw");
        } catch (IOException e) {
            status.setText("Firmware kopyalanamadı: " + e.getMessage());
            return;
        }

        connection = usbManager.openDevice(tuner);
        if (connection == null) {
            status.setText("Tuner açılamadı.");
            return;
        }

        status.setText("Tuner hazırlanıyor, bekle...");
        int fd = connection.getFileDescriptor();
        String directory = getFilesDir().getAbsolutePath();

        new Thread(() -> {
            String result = openTuner(fd, VENDOR_ID, PRODUCT_ID, directory);
            runOnUiThread(() -> {
                ready = result.contains("TUNER HAZIR");
                if (ready && verticalWorks()) {
                    setVertical(preferences().getInt("vertical", 0));
                }
                prepare.setVisibility(ready ? View.GONE : View.VISIBLE);
                status.setText(ready
                        ? "TUNER HAZIR! Kanala bas ya da Menü'den kanal ara."
                        : result);
                // Liste bossa arama kendiliginden baslar
                if (ready && channels.isEmpty() && !scanning) {
                    scanAll();
                } else if (ready && currentKey == null && !scanning) {
                    playLast();
                }
                if (ready && !channels.isEmpty()) {
                    offerWeeklyCheck();
                }
            });
        }).start();
    }

    private void scanAll() {
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }

        scanning = true;
        stopRequested = false;
        stopRecording();
        playRequest++;
        player.stop();
        List<int[]> saved = frequencies();
        boolean vertical = verticalWorks();
        if (vertical) {
            for (int[] f : VERTICAL_TRANSPONDERS) {
                saved.add(new int[] {f[0] + VERTICAL, f[1]});
            }
        }
        currentKey = null;
        refresh();
        status.setText("Frekans listesi okunuyor, 20 saniye bekle...");

        worker.execute(() -> {
            // anahtar: servis ve isim, ayni kanal iki kez eklenmesin
            Map<String, String> found = new LinkedHashMap<>();
            Map<Integer, Integer> transponders = new LinkedHashMap<>();

            if (tune(START_FREQUENCY, START_SYMBOL_RATE, true)) {
                readScan(scan(15), START_FREQUENCY, START_SYMBOL_RATE, found, transponders);
            }
            transponders.remove(START_FREQUENCY);
            for (int[] extra : saved) {
                if (!contains(transponders, extra[0])) {
                    transponders.put(extra[0], extra[1]);
                }
            }
            int total = transponders.size();

            int index = 0;
            for (Map.Entry<Integer, Integer> tp : transponders.entrySet()) {
                if (stopRequested) {
                    break;
                }
                index++;
                int frequency = tp.getKey() % VERTICAL;
                boolean isVertical = tp.getKey() >= VERTICAL;
                int symbolRate = tp.getValue();
                String progress = "Aranıyor " + index + "/" + total + " (" + frequency
                        + (isVertical ? " V), " : " H), ") + found.size() + " kanal";
                runOnUiThread(() -> status.setText(progress));

                if (tune(frequency, symbolRate, !isVertical)) {
                    readScan(scan(4), tp.getKey(), symbolRate, found, null);
                }
            }
            finishScan(found, found.isEmpty()
                    ? "Kanal bulunamadı. Çanak kablosunu kontrol et." : null);
        });
    }

    // Kayitli frekans listesi: her satir "frekans|sembol"
    private List<int[]> frequencies() {
        String text = preferences().getString("frequencies", null);
        List<int[]> list = new ArrayList<>();
        if (text == null) {
            list.add(new int[] {START_FREQUENCY, START_SYMBOL_RATE});
            for (int[] extra : EXTRA_TRANSPONDERS) {
                list.add(extra);
            }
            return list;
        }
        for (String line : text.split("\n")) {
            String[] part = line.split("\\|");
            if (part.length == 2) {
                try {
                    list.add(new int[] {Integer.parseInt(part[0]), Integer.parseInt(part[1])});
                } catch (NumberFormatException e) {
                    // bozuk satir atlanir
                }
            }
        }
        return list;
    }

    private void saveFrequencies(List<int[]> list) {
        list.sort(Comparator.comparingInt(f -> f[0]));
        StringBuilder text = new StringBuilder();
        for (int[] f : list) {
            text.append(f[0]).append('|').append(f[1]).append('\n');
        }
        preferences().edit().putString("frequencies", text.toString()).apply();
    }

    // Ayni frekans varsa sembol oranini gunceller
    private void addFrequency(int frequency, int symbolRate) {
        List<int[]> list = frequencies();
        list.removeIf(f -> f[0] == frequency);
        list.add(new int[] {frequency, symbolRate});
        saveFrequencies(list);
    }

    private void showFrequencies() {
        List<int[]> list = frequencies();
        String[] items = new String[list.size()];
        for (int i = 0; i < items.length; i++) {
            items[i] = list.get(i)[0] + " H  •  " + list.get(i)[1];
        }
        new AlertDialog.Builder(this)
                .setTitle("Frekans listesi (" + items.length + ")")
                .setItems(items, (dialog, which) -> showFrequency(list.get(which)))
                .setPositiveButton("Yeni ekle", (dialog, which) -> newFrequency())
                .setNegativeButton("Kapat", null)
                .show();
    }

    private void showFrequency(int[] f) {
        String[] items = {"Bu frekansı tara", "Listeden sil"};
        new AlertDialog.Builder(this)
                .setTitle(f[0] + " H  •  " + f[1])
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        searchOne(f[0], f[1]);
                    } else {
                        List<int[]> list = frequencies();
                        list.removeIf(other -> other[0] == f[0]);
                        saveFrequencies(list);
                        showFrequencies();
                    }
                })
                .show();
    }

    private void newFrequency() {
        askFrequency("Frekans ekle", "Ekle", (frequency, symbolRate) -> {
            addFrequency(frequency, symbolRate);
            showFrequencies();
        });
    }

    private void manualSearch() {
        askFrequency("Manuel arama", "Ara", this::searchOne);
    }

    // Tek frekansi tarar; bulunan yeni kanallar listenin sonuna eklenir
    private void searchOne(int frequency, int symbolRate) {
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            toast("Arama sürüyor");
            return;
        }

        scanning = true;
        stopRequested = false;
        stopRecording();
        playRequest++;
        player.stop();
        currentKey = null;
        refresh();
        status.setText("Aranıyor: " + frequency + " H, bekle...");

        worker.execute(() -> {
            Map<String, String> found = new LinkedHashMap<>();
            boolean locked = tune(frequency, symbolRate, true);
            if (locked) {
                readScan(scan(8), frequency, symbolRate, found, null);
            }
            String message = !locked ? "Sinyal yok: " + frequency + " H"
                    : found.isEmpty() ? "Bu frekansta şifresiz TV kanalı bulunamadı." : null;
            runOnUiThread(() -> {
                if (locked) {
                    addFrequency(frequency, symbolRate);
                }
            });
            finishScan(found, message);
        });
    }

    private interface FrequencyResult {
        void accept(int frequency, int symbolRate);
    }

    private void askFrequency(String title, String button, FrequencyResult result) {
        EditText frequency = new EditText(this);
        frequency.setHint("Frekans (MHz), örnek 12423");
        frequency.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText symbolRate = new EditText(this);
        symbolRate.setHint("Sembol oranı, örnek 30000");
        symbolRate.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextView note = label(verticalWorks() ? "Frekans yatay (H) sayılır."
                : "Sadece yatay (H) frekans yaz.", 14, MUTED);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        form.addView(frequency);
        form.addView(symbolRate);
        form.addView(note);

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(form)
                .setPositiveButton(button, (dialog, which) -> {
                    try {
                        int f = Integer.parseInt(frequency.getText().toString().trim());
                        int sr = Integer.parseInt(symbolRate.getText().toString().trim());
                        if (f < 10700 || f > 12750 || sr < 1000 || sr > 45000) {
                            toast("Değerleri kontrol et");
                            return;
                        }
                        result.accept(f, sr);
                    } catch (NumberFormatException e) {
                        toast("İki kutuya da sayı yaz");
                    }
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    // Tek kanali elle ekler; servis numarasi ilk acilista bulunur
    private void addByHand() {
        EditText name = input("Kanal adı", InputType.TYPE_CLASS_TEXT);
        EditText frequency = input("Frekans (MHz), örnek 11794", InputType.TYPE_CLASS_NUMBER);
        EditText symbolRate = input("Sembol oranı, örnek 30000", InputType.TYPE_CLASS_NUMBER);
        CheckBox vertical = new CheckBox(this);
        vertical.setText("Dikey (V)");
        CheckBox radio = new CheckBox(this);
        radio.setText("Radyo");
        EditText video = input("Görüntü PID (bilmiyorsan boş)", InputType.TYPE_CLASS_NUMBER);
        EditText audio = input("Ses PID (bilmiyorsan boş)", InputType.TYPE_CLASS_NUMBER);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        for (View field : new View[] {name, frequency, symbolRate, vertical, radio,
                video, audio}) {
            form.addView(field);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Elle kanal ekle")
                .setView(scroll)
                .setPositiveButton("Ekle", null)
                .setNegativeButton("Vazgeç", null)
                .show();
        // hata olursa pencere kapanmasin, yazilanlar kaybolmasin
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = name.getText().toString().replace('|', ' ').replace('\n', ' ').trim();
            int f = number(frequency);
            int sr = number(symbolRate);
            boolean isRadio = radio.isChecked();
            int videoPid = isRadio || isBlank(video) ? 0x1FFF : number(video);
            int audioPid = isBlank(audio) ? 0x1FFF : number(audio);
            if (title.isEmpty()) {
                toast("Kanal adını yaz");
            } else if (f < 10700 || f > 12750) {
                toast("Frekans 10700 ile 12750 arasında olmalı");
            } else if (sr < 1000 || sr > 45000) {
                toast("Sembol oranı 1000 ile 45000 arasında olmalı");
            } else if (videoPid < 1 || videoPid > 0x1FFF || audioPid < 1 || audioPid > 0x1FFF) {
                toast("PID 1 ile 8190 arasında olmalı ya da boş kalmalı");
            } else {
                Channel c = Channel.parse(f + (vertical.isChecked() ? "V" : "")
                        + (isRadio ? "R" : "") + "P|" + sr + "|0|8191|" + videoPid + "|"
                        + audioPid + "|" + title);
                for (Channel other : channels) {
                    if (other.key().equals(c.key())) {
                        toast("Bu kanal zaten var: " + other.name);
                        return;
                    }
                }
                channels.add(c);
                save();
                refresh();
                status.setText("Eklendi: " + title + "  •  aramaya adını yazarak bulabilirsin");
                dialog.dismiss();
            }
        });
    }

    private EditText input(String hint, int type) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setInputType(type);
        return field;
    }

    private boolean isBlank(EditText field) {
        return field.getText().toString().trim().isEmpty();
    }

    // Sayi degilse -1
    private int number(EditText field) {
        try {
            return Integer.parseInt(field.getText().toString().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // Uydu listesinde bu frekans (birkac MHz farkla) zaten var mi?
    private boolean contains(Map<Integer, Integer> transponders, int frequency) {
        for (int known : transponders.keySet()) {
            if (Math.abs(known - frequency) <= 3) {
                return true;
            }
        }
        // 12207 ilk adimda tarandi
        return Math.abs(START_FREQUENCY - frequency) <= 1;
    }

    // Arama sonucunu okur. Dikey frekanslarda encoded = frekans + VERTICAL
    private void readScan(byte[] data, int encoded, int symbolRate,
            Map<String, String> found, Map<Integer, Integer> transponders) {
        String frequency = (encoded % VERTICAL) + (encoded >= VERTICAL ? "V" : "");
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length == 4 && part[0].equals("T")) {
                boolean isVertical = part[3].equals("V");
                if (transponders != null && (!isVertical || verticalWorks())) {
                    transponders.put(Integer.parseInt(part[1]) + (isVertical ? VERTICAL : 0),
                            Integer.parseInt(part[2]));
                }
            } else if (part.length == 6 && part[0].equals("C")) {
                String name = part[5].isEmpty() ? "Kanal " + part[1] : part[5];
                // frekans|sembol|servis|pmt|video|ses|isim
                found.put(part[1] + "|" + name, frequency + "|" + symbolRate + "|"
                        + part[1] + "|" + part[2] + "|" + part[3] + "|" + part[4]
                        + "|" + name);
            }
        }
    }

    private boolean verticalWorks() {
        return preferences().getInt("vertical", -1) >= 0;
    }

    // Dikey (13 V) icin butun yontemleri sirayla dener
    private void testVertical() {
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            toast("Arama sürüyor");
            return;
        }

        scanning = true;
        stopRequested = false;
        stopRecording();
        playRequest++;
        player.stop();
        currentKey = null;
        refresh();
        status.setText("Dikey testi başlıyor...");

        worker.execute(() -> {
            // Oynatici kapiyi birakana kadar bekle
            pause(500);
            int count = verticalCount();
            int works = -1;
            boolean verticalSeen = false;
            boolean horizontalSeen = false;
            for (int method = 0; method < count && !stopRequested; method++) {
                String progress = "Dikey / yatay testi: deneme " + (method + 1) + "/" + count
                        + "\nBirkaç dakika sürebilir, bekle...";
                runOnUiThread(() -> status.setText(progress));
                setVertical(method);
                // Once yatay: gerilim her denemede yeniden yazilsin
                tune(START_FREQUENCY, START_SYMBOL_RATE, true);
                // Kilitlenmek yetmez: komsu frekans da kilitlenir, icerige bakilir
                if (!tune(TRT_FREQUENCY, TRT_SYMBOL_RATE, false)
                        || !hasVideo(findServices(3), TRT_VIDEO)) {
                    continue;
                }
                verticalSeen = true;
                if (tune(START_FREQUENCY, START_SYMBOL_RATE, true)
                        && hasVideo(findServices(3), ATV_VIDEO)) {
                    horizontalSeen = true;
                    works = method;
                    break;
                }
            }
            int result = works;
            boolean sawVertical = verticalSeen;
            setVertical(result >= 0 ? result : 0);
            tune(START_FREQUENCY, START_SYMBOL_RATE, true);
            if (result < 0 && !horizontalSeen) {
                horizontalSeen = hasVideo(findServices(3), ATV_VIDEO);
            }
            boolean sawHorizontal = horizontalSeen;
            runOnUiThread(() -> {
                scanning = false;
                if (result >= 0) {
                    preferences().edit().putInt("vertical", result).apply();
                    status.setText("YATAY ve DİKEY doğrulandı! Yöntem " + (result + 1)
                            + ". Kanal açabilirsin.");
                } else {
                    status.setText(stopRequested ? "Test durduruldu."
                            : "Uygun yöntem bulunamadı (" + count + " deneme). Dikey yayın: "
                            + (sawVertical ? "görüldü" : "yok") + ", yatay yayın: "
                            + (sawHorizontal ? "görüldü" : "yok"));
                }
            });
        });
    }

    // TKGS frekanslarini sirayla dener, tabloyu okur ve onay ister
    // Haftada bir TKGS kontrolu onerilir
    private void offerWeeklyCheck() {
        long now = System.currentTimeMillis();
        if (scanning || recording || isFinishing()
                || !preferences().getBoolean("tkgsAuto", true)
                || now - preferences().getLong("tkgsAt", 0) < WEEK) {
            return;
        }
        preferences().edit().putLong("tkgsAt", now).apply();
        confirm("Haftalık kanal listesi kontrolü yapılsın mı? "
                + "Yayın kısa süre durur (yaklaşık 1 dakika).", () -> {
            resumeAfterTkgs = true;
            startTkgs();
        });
    }

    private void startTkgs() {
        boolean resume = resumeAfterTkgs;
        resumeAfterTkgs = false;
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            toast("Arama sürüyor");
            return;
        }
        scanning = true;
        stopRequested = false;
        stopRecording();
        playRequest++;
        player.stop();
        currentKey = null;
        refresh();
        status.setText("TKGS başlıyor...");
        boolean vertical = verticalWorks();

        worker.execute(() -> {
            List<Channel> found = new ArrayList<>();
            boolean locked = false;
            for (int[] t : TKGS_TRANSPONDERS) {
                if (stopRequested || !found.isEmpty()) {
                    break;
                }
                if (t[2] == 0 && !vertical) {
                    continue;
                }
                String where = t[0] + (t[2] == 1 ? " H" : " V");
                runOnUiThread(() -> status.setText("TKGS okunuyor: " + where
                        + " (1 dakika sürebilir)"));
                if (!tune(t[0], t[1], t[2] == 1)) {
                    continue;
                }
                locked = true;
                try {
                    found = parseTkgs(readTkgs(60));
                } catch (RuntimeException e) {
                    // beklenmeyen bicim: siradaki frekansi dene
                    found = new ArrayList<>();
                }
            }
            List<Channel> result = found;
            boolean heard = locked;
            String problem = stopRequested ? "TKGS durduruldu."
                    : !locked ? "TKGS frekanslarında sinyal yok. Dikey testini kontrol et."
                    : "TKGS tablosu okunamadı.";
            runOnUiThread(() -> {
                scanning = false;
                if (!heard) {
                    // sinyal yoktu: sonraki acilista yine sorulsun
                    preferences().edit().remove("tkgsAt").apply();
                }
                if (resume && started) {
                    playLast();
                }
                if (result.isEmpty()) {
                    status.setText(problem);
                    return;
                }
                preferences().edit().putLong("tkgsAt", System.currentTimeMillis()).apply();
                if (text(merged(result)).equals(channelText())) {
                    status.setText("Kanal listesi güncel.");
                    toast("Kanal listesi güncel");
                    return;
                }
                status.setText("TKGS: " + result.size() + " şifresiz TV kanalı bulundu.");
                confirm(result.size() + " kanal TKGS sırasına dizilsin mi?\n"
                        + "Listende olup TKGS'de olmayanlar sona kalır. Eski liste saklanır.",
                        () -> applyTkgs(result));
            });
        });
    }

    // TKGS sirasina gore yeni liste; mevcut listeye dokunmaz
    private List<Channel> merged(List<Channel> wanted) {
        List<Channel> left = new ArrayList<>();
        for (Channel c : channels) {
            left.add(Channel.parse(c.line()));
        }
        List<Channel> result = new ArrayList<>();
        for (Channel w : wanted) {
            Channel match = null;
            for (Channel c : left) {
                if (c.service == w.service && c.vertical == w.vertical
                        && Math.abs(c.frequency - w.frequency) <= 3) {
                    match = c;
                    break;
                }
            }
            if (match == null) {
                // Turksat listesinden gelip henuz acilmamis kanal: ada gore eslesir
                for (Channel c : left) {
                    if (c.listed && c.service == 0 && c.type == 0 && c.vertical == w.vertical
                            && Math.abs(c.frequency - w.frequency) <= 3
                            && plain(c.name).equals(plain(w.name))) {
                        c.service = w.service;
                        match = c;
                        break;
                    }
                }
            }
            if (match != null) {
                left.remove(match);
                result.add(match);
            } else {
                result.add(w);
            }
        }
        result.addAll(left);
        return result;
    }

    private void applyTkgs(List<Channel> wanted) {
        if (scanning) {
            toast("Önce aramayı durdur");
            return;
        }
        preferences().edit().putString("beforeTkgs", channelText()).apply();
        List<Channel> result = merged(wanted);
        int added = result.size() - channels.size();
        channels.clear();
        channels.addAll(result);
        save();
        refresh();
        status.setText("TKGS uygulandı: " + channels.size() + " kanal (" + added + " yeni).");
    }

    private static int word(byte[] b, int at) {
        return (b[at] & 0xFF) << 8 | (b[at + 1] & 0xFF);
    }

    // BCD sayi; bozuksa -1
    private static long decimal(byte[] b, int at, int length) {
        long total = 0;
        for (int i = at; i < at + length; i++) {
            int high = (b[i] & 0xF0) >> 4;
            int low = b[i] & 0x0F;
            if (high > 9 || low > 9) {
                return -1;
            }
            total = total * 100 + high * 10 + low;
        }
        return total;
    }

    // Verilen yerde bir frekans kaydi basliyor mu
    private static int deliveryAt(byte[] b, int at) {
        if (at + 2 >= b.length) {
            return -1;
        }
        int size = b[at] & 0xFF;
        if (size < 13 || at + 1 + size >= b.length || (b[at + 1 + size] & 0xFF) != 0x42) {
            return -1;
        }
        for (int d = at + 1; d + 2 <= at + 1 + size; d += 2 + (b[d + 1] & 0xFF)) {
            if ((b[d] & 0xFF) == 0x43 && (b[d + 1] & 0xFF) == 11 && d + 13 <= at + 1 + size) {
                return d + 2;
            }
        }
        return -1;
    }

    private static String dvbText(byte[] b, int at, int length) {
        if (length <= 0) {
            return "";
        }
        int lead = b[at] & 0xFF;
        String charset = "windows-1254";
        int skip = 0;
        if (lead == 0x15) {
            charset = "UTF-8";
            skip = 1;
        } else if (lead == 0x10) {
            skip = Math.min(3, length);
        } else if (lead < 0x20) {
            skip = 1;
        }
        return new String(b, at + skip, length - skip, Charset.forName(charset))
                .replaceAll("[\\p{Cntrl}|]", " ").trim();
    }

    // Tablodan sifresiz TV kanallarini kanal numarasi sirasiyla cikarir.
    // Sira: frekans kaydi, o frekansin servis tablosu (0x42), numarali liste.
    static List<Channel> parseTkgs(byte[] b) {
        Map<Integer, Channel> byNumber = new TreeMap<>();
        if (b.length < 4) {
            return new ArrayList<>();
        }
        int from = 2 + word(b, 0);
        int at = -1;
        for (int i = from; i < Math.min(b.length, from + 512); i++) {
            if (deliveryAt(b, i) >= 0) {
                at = i;
                break;
            }
        }
        while (at >= 0 && at < b.length && b[at] != 0) {
            int delivery = deliveryAt(b, at);
            if (delivery < 0) {
                break;
            }
            long frequency = decimal(b, delivery, 4);
            long orbit = decimal(b, delivery + 4, 2);
            boolean east = (b[delivery + 6] & 0x80) != 0;
            boolean vertical = ((b[delivery + 6] >> 5) & 3) == 1;
            long rate = decimal(b, delivery + 7, 3);
            int tail = (b[delivery + 10] & 0xF0) >> 4;
            at += 1 + (b[at] & 0xFF);

            // servisler: ad, tur ve sifre durumu
            Map<Integer, String> names = new HashMap<>();
            int part;
            int lastPart;
            do {
                if ((b[at] & 0xFF) != 0x42) {
                    return new ArrayList<>(byNumber.values());
                }
                int stop = at + 3 + (word(b, at + 1) & 0x0FFF);
                part = b[at + 6] & 0xFF;
                lastPart = b[at + 7] & 0xFF;
                int service = at + 11;
                while (service < stop - 4) {
                    int id = word(b, service);
                    boolean scrambled = (b[service + 3] & 0x10) != 0;
                    int length = word(b, service + 3) & 0x0FFF;
                    int end = service + 5 + length;
                    for (int d = service + 5; d + 2 <= end; d += 2 + (b[d + 1] & 0xFF)) {
                        if ((b[d] & 0xFF) == 0x48 && (b[d + 1] & 0xFF) >= 3) {
                            int kind = b[d + 2] & 0xFF;
                            int provider = b[d + 3] & 0xFF;
                            int name = d + 4 + provider;
                            boolean television = kind == 0x01 || kind == 0x11
                                    || kind == 0x16 || kind == 0x19 || kind == 0x1F;
                            if (television && !scrambled && name < end) {
                                names.put(id, dvbText(b, name + 1, b[name] & 0xFF));
                            }
                        }
                    }
                    service = end;
                }
                at = stop;
            } while (part < lastPart);

            // numarali liste: kanal numarasi + PMT bolumu
            int stop = at + 2 + word(b, at);
            int entry = at + 2;
            boolean turksat = orbit == 420 && east && frequency > 0 && rate > 0 && tail <= 9;
            while (entry < stop && (b[entry + 2] & 0xFF) == 0x02) {
                int number = word(b, entry);
                int id = word(b, entry + 5);
                String name = names.get(id);
                if (turksat && name != null && !name.isEmpty()) {
                    Channel c = new Channel();
                    c.frequency = (int) (frequency / 100);
                    c.symbolRate = (int) ((rate * 10 + tail) / 10);
                    c.vertical = vertical;
                    c.service = id;
                    // PID'leri surucu yayindan ogrenir
                    c.pmt = 0x1FFF;
                    c.video = 0x1FFF;
                    c.audio = 0x1FFF;
                    c.name = name;
                    byNumber.put(number, c);
                }
                entry += 5 + (word(b, entry + 3) & 0x0FFF);
            }
            at = stop;
        }
        return new ArrayList<>(byNumber.values());
    }

    private void finishScan(Map<String, String> found, String message) {
        List<Channel> result = new ArrayList<>();
        for (String line : found.values()) {
            Channel c = Channel.parse(line);
            if (c != null) {
                result.add(c);
            }
        }
        result.sort(byName());

        runOnUiThread(() -> {
            scanning = false;
            // Eski sira ve verdigin isimler korunur, yeni kanallar sona eklenir
            Map<String, Channel> old = new LinkedHashMap<>();
            for (Channel c : channels) {
                old.put(c.key(), c);
            }
            int added = 0;
            for (Channel c : result) {
                Channel existing = old.get(c.key());
                if (existing == null) {
                    for (Channel other : channels) {
                        if (other.listed && sameBroadcast(other, c)) {
                            other.service = c.service;
                            other.pmt = c.pmt;
                            existing = other;
                            break;
                        }
                    }
                    if (existing != null) {
                        continue;
                    }
                    channels.add(c);
                    added++;
                } else {
                    existing.symbolRate = c.symbolRate;
                    existing.pmt = c.pmt;
                    existing.video = c.video;
                    existing.audio = c.audio;
                }
            }
            save();
            refresh();
            status.setText(message != null ? message
                    : channels.size() + " kanal (" + added + " yeni).");
        });
    }

    private SharedPreferences preferences() {
        return getSharedPreferences("uydutv", Context.MODE_PRIVATE);
    }

    private void loadChannels(String text) {
        channels.clear();
        for (String line : text.split("\n")) {
            Channel c = Channel.parse(line);
            if (c != null) {
                channels.add(c);
            }
        }
    }

    private String channelText() {
        return text(channels);
    }

    private static String text(List<Channel> list) {
        StringBuilder text = new StringBuilder();
        for (Channel c : list) {
            text.append(c.line()).append('\n');
        }
        return text.toString();
    }

    private void save() {
        preferences().edit().putString("channels", channelText()).apply();
    }

    // Listeyi ekrana yazar (arama kutusuna gore suzer)
    private void refresh() {
        String wanted = search.getText().toString().trim().toLowerCase(TURKISH);
        findCopies();
        shown.clear();
        for (Channel c : channels) {
            if (c.name.toLowerCase(TURKISH).contains(wanted) && inCategory(c)) {
                shown.add(c);
            }
        }
        orderShown();
        if (category.equals(COPIES)) {
            // ayni adlilar alt alta gelsin
            Collections.sort(shown, (a, b) -> copyName(a).compareTo(copyName(b)));
        }
        adapter.clear();
        adapter.addAll(shown);
        adapter.notifyDataSetChanged();
        Channel playing = current();
        title.setText(playing != null ? playing.name
                : channels.size() + " kanal");
        playingBadge.removeAllViews();
        if (playing != null) {
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(56), dp(56));
            size.rightMargin = dp(12);
            playingBadge.addView(badge(playing.name), size);
        }
    }

    private void play(Channel c) {
        if (!ready) {
            status.setText("Önce '⚡ Hazırla' düğmesine bas ve bitmesini bekle.");
            return;
        }
        if (scanning) {
            status.setText("Arama sürüyor. Bitmesini bekle ya da durdur.");
            return;
        }

        radioDemo = false;
        if (c.type == 'S') {
            status.setText("Şifreli kanal, bu uygulama açamaz: " + c.name);
            toast("Şifreli kanal açılamaz");
            return;
        }
        if (isLocked(c) && !c.key().equals(unlockedKey)) {
            askPin(c.name + " kilitli. Şifre:", () -> {
                unlockedKey = c.key();
                play(c);
            });
            return;
        }
        if (!c.key().equals(unlockedKey)) {
            unlockedKey = null;
        }
        if (!c.key().equals(currentKey)) {
            stopRecording();
            if (currentKey != null) {
                previousKey = currentKey;
            }
        }
        endTimeshift();
        int request = ++playRequest;
        playingFile = false;
        currentKey = c.key();
        player.stop();
        status.setText("Açılıyor: " + c.name);
        refresh();
        showBanner(c);

        worker.execute(() -> {
            boolean locked = tune(c.frequency, c.symbolRate, !c.vertical);
            boolean found = true;
            String report = "";
            if (locked && c.listed && c.service == 0) {
                // yayini kisaca okuyup servis numarasini bul
                byte[] onTransport = findServices(4);
                Channel match = matching(c, onTransport);
                found = match != null;
                if (!found) {
                    report = "\n" + diagnose(c, onTransport);
                }
                if (found) {
                    c.pmt = match.pmt;
                    c.service = match.service;
                }
            }
            if (locked && found) {
                setChannel(c.service, c.pmt, c.video, c.audio);
            }
            boolean onAir = found;
            String why = report;
            runOnUiThread(() -> {
                // bu arada baska kanala basildiysa vazgec
                if (request != playRequest) {
                    return;
                }
                if (!locked) {
                    currentKey = null;
                    refresh();
                    status.setText("Sinyal yok: " + c.name);
                    return;
                }
                if (!onAir) {
                    currentKey = null;
                    refresh();
                    status.setText("Bu frekansta bulunamadı: " + c.name + why);
                    return;
                }
                if (c.listed) {
                    save();
                }
                player.setMediaItem(new MediaItem.Builder()
                        .setUri("udp://127.0.0.1:5560")
                        .setMimeType(MimeTypes.VIDEO_MP2T)
                        .build());
                player.prepare();
                player.play();
                preferences().edit().putString("last", c.key()).apply();
                addRecent(c.key());
                Set<String> keys = dead();
                if (keys.remove(c.key())) {
                    saveDead(keys);
                    refresh();
                }
                status.setText("Canlı yayın  •  " + c.frequency + " " + c.polarization());
            });
        });
    }

    private static void pause(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Okunan yayinda bu goruntu numarali kanal var mi
    private static boolean hasVideo(byte[] data, int video) {
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length == 6 && part[0].equals("C")
                    && part[3].equals(String.valueOf(video))) {
                return true;
            }
        }
        return false;
    }

    // Hata ekrani: yayinda ne okundugunu yazar
    private String diagnose(Channel c, byte[] data) {
        int count = 0;
        StringBuilder names = new StringBuilder();
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length == 6 && part[0].equals("C")) {
                count++;
                if (count <= 6) {
                    names.append(count == 1 ? "" : ", ").append(part[5])
                            .append(" ").append(part[4]).append("/").append(part[3]);
                }
            }
        }
        Channel match = matching(c, data);
        return "Aranan: S" + c.service + " P" + c.pmt + " V" + c.video + " A" + c.audio
                + "\nOkunan kanal: " + count
                + (match == null ? "\n" + names
                : "\nBulunan: S" + match.service + " P" + match.pmt
                        + " V" + match.video + " A" + match.audio);
    }

    // Yayindaki servislerden listedeki kanala uyani: once PID, sonra ad
    private Channel matching(Channel c, byte[] data) {
        Channel byAudio = null;
        Channel byName = null;
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n")) {
            String[] part = line.split("\\|", 6);
            if (part.length != 6 || !part[0].equals("C")) {
                continue;
            }
            Channel other = Channel.parse(c.frequency + "|" + c.symbolRate + "|" + part[1] + "|"
                    + part[2] + "|" + part[3] + "|" + part[4] + "|" + part[5]);
            if (other == null) {
                continue;
            }
            if (other.video == c.video && other.audio == c.audio) {
                return other;
            }
            boolean sameVideo = c.type != 'R' && c.video != 8191 && other.video == c.video;
            if (sameVideo || (c.type == 'R' && other.audio == c.audio)) {
                byAudio = other;
            }
            if (plain(other.name).equals(plain(c.name))) {
                byName = other;
            }
        }
        return byAudio != null ? byAudio : byName;
    }

    // Ayni yayin mi: frekans birkac MHz oynayabilir
    private boolean sameBroadcast(Channel a, Channel b) {
        return a.vertical == b.vertical && Math.abs(a.frequency - b.frequency) <= 3
                && ((a.video == b.video && a.audio == b.audio)
                || plain(a.name).equals(plain(b.name)));
    }

    // Kumandada onceki / sonraki kanal
    private void step(int direction) {
        if (playingFile && currentKey == null
                && player.getPlaybackState() != Player.STATE_IDLE) {
            player.seekTo(Math.max(0, player.getCurrentPosition() + direction * 10000L));
            return;
        }
        // Bir sekme seciliyse o sekmedeki kanallar arasinda gezilir
        List<Channel> list = shown.contains(current()) ? shown : channels;
        if (list.isEmpty()) {
            return;
        }
        int index = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).key().equals(currentKey)) {
                index = i;
            }
        }
        int size = list.size();
        int next = index < 0 ? 0 : (index + direction + size) % size;
        // Ok tuslari ve kaydirma kilitli kanallari atlar
        boolean radio = current() != null && current().type == 'R';
        for (int tries = 0; tries < size && (isLocked(list.get(next)) || list.get(next).type == 'S'
                || (list == channels && !radio && list.get(next).type == 'R')
                || (list == channels && isHidden(list.get(next)))); tries++) {
            next = (next + direction + size) % size;
        }
        Channel c = list.get(next);
        if (isLocked(c)) {
            toast("Bu bölümdeki kanallar kilitli");
            return;
        }
        if (!fullScreen) {
            toast((channels.indexOf(c) + 1) + ".  " + c.name);
        }
        play(c);
    }

    private final Runnable openTyped = () -> {
        int number = typed.length() == 0 ? 0 : Integer.parseInt(typed.toString());
        typed.setLength(0);
        if (number >= 1 && number <= channels.size()) {
            play(channels.get(number - 1));
        } else {
            toast("Böyle bir kanal yok");
        }
    };

    private void typeDigit(int digit) {
        if (typed.length() >= 4) {
            typed.setLength(0);
        }
        typed.append(digit);
        toast("Kanal " + typed);
        handler.removeCallbacks(openTyped);
        handler.postDelayed(openTyped, 1500);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    // Kumanda ve klavye tuslari
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;

        if (key == KeyEvent.KEYCODE_CHANNEL_UP || key == KeyEvent.KEYCODE_MEDIA_NEXT
                || (fullScreen && key == KeyEvent.KEYCODE_DPAD_UP)) {
            if (down && event.getRepeatCount() == 0) {
                step(1);
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_CHANNEL_DOWN || key == KeyEvent.KEYCODE_MEDIA_PREVIOUS
                || (fullScreen && key == KeyEvent.KEYCODE_DPAD_DOWN)) {
            if (down && event.getRepeatCount() == 0) {
                step(-1);
            }
            return true;
        }
        if (fullScreen && (key == KeyEvent.KEYCODE_DPAD_CENTER
                || key == KeyEvent.KEYCODE_ENTER)) {
            if (!down) {
                setFullScreen(false);
                listView.requestFocus();
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_LAST_CHANNEL) {
            if (down && event.getRepeatCount() == 0) {
                playPrevious();
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_MENU) {
            if (down && event.getRepeatCount() == 0) {
                showMenu();
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_SEARCH) {
            if (down) {
                setFullScreen(false);
                search.requestFocus();
            }
            return true;
        }
        if (!search.hasFocus()) {
            int digit = -1;
            if (key >= KeyEvent.KEYCODE_0 && key <= KeyEvent.KEYCODE_9) {
                digit = key - KeyEvent.KEYCODE_0;
            } else if (key >= KeyEvent.KEYCODE_NUMPAD_0 && key <= KeyEvent.KEYCODE_NUMPAD_9) {
                digit = key - KeyEvent.KEYCODE_NUMPAD_0;
            }
            if (digit >= 0) {
                if (down && event.getRepeatCount() == 0) {
                    typeDigit(digit);
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    // Bolumlere ayrilmis menu; kumandayla da gezilir
    private void showMenu() {
        setFullScreen(false);
        Dialog dialog = new Dialog(this, android.R.style.Theme_Material_Dialog_NoActionBar);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundColor(BACKGROUND);
        list.setPadding(dp(18), dp(14), dp(18), dp(18));

        section(list, "ARAMA");
        item(list, dialog, scanning ? "⏹  Aramayı durdur" : "📡  Otomatik arama", () -> {
            if (scanning) {
                stopRequested = true;
                status.setText("Durduruluyor...");
            } else {
                scanAll();
            }
        });
        item(list, dialog, "↕  Dikey (V) testi", this::testVertical);
        item(list, dialog, "🎯  Manuel arama", this::manualSearch);
        item(list, dialog, "➕  Elle kanal ekle", this::addByHand);
        item(list, dialog, "➕  Frekans ekle", this::newFrequency);
        item(list, dialog, "📋  Frekans listesi / sil", this::showFrequencies);

        section(list, "YAYIN");
        item(list, dialog, "📺  Program bilgisi", this::showProgramme);
        item(list, dialog, "🔔  Program hatırlat", this::showReminders);
        item(list, dialog, "⏰  Zamanlı kayıt", this::scheduleRecording);
        item(list, dialog, "📸  Ekran fotoğrafı", this::takePhoto);
        item(list, dialog, "⏸  Canlı yayını duraklat", this::pauseLive);
        item(list, dialog, "🎤  Sesle kanal ara", this::voiceSearch);
        item(list, dialog, "🌐  Ses dili / altyazı", this::chooseTrack);
        item(list, dialog, "🔊  Ses dengeleme: " + (preferences().getBoolean("level", false)
                ? "açık" : "kapalı"), this::toggleLevel);
        item(list, dialog, "📶  Sesli çanak ayarı", this::showSignal);
        item(list, dialog, "🩺  Çalışmayan kanalları bul",
                () -> confirm("Frekanslar tek tek denenecek, birkaç dakika sürebilir. "
                        + "Kanal silinmez. Başlansın mı?", this::checkChannels));
        item(list, dialog, "📼  Kayıtlarım", this::showRecordings);
        item(list, dialog, recording ? "⏹  Kaydı durdur" : "⏺  Kayıt başlat", () -> {
            if (recording) {
                stopRecording();
            } else {
                chooseRecording();
            }
        });
        item(list, dialog, "⏲  Uyku zamanlayıcı", this::showSleep);

        section(list, "KANALLAR");
        item(list, dialog, "🔍  Hızlı kanal arama", () -> {
            search.requestFocus();
            InputMethodManager keyboard =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            keyboard.showSoftInput(search, 0);
        });
        item(list, dialog, "✏  Seçili kanalı düzenle / taşı / sil", () -> {
            Channel c = current();
            if (c != null) {
                showChannelMenu(c);
            } else {
                toast("Önce bir kanal aç ya da listede kanala basılı tut");
            }
        });
        item(list, dialog, "🛰  Türksat listesini yükle", this::loadBuiltInList);
        item(list, dialog, "🗂  Aynı kanalları ayır: "
                + (preferences().getBoolean("copies", true) ? "açık" : "kapalı"),
                this::toggleCopies);
        item(list, dialog, "🧹  Kopyaları dene ve sil", this::cleanCopies);
        if (!preferences().getString("beforeClean", "").isEmpty()) {
            item(list, dialog, "↩  Silinen kopyaları geri getir",
                    () -> confirm("Temizlikten önceki liste geri gelsin mi?", () -> {
                        if (scanning) {
                            toast("Önce aramayı durdur");
                            return;
                        }
                        loadChannels(preferences().getString("beforeClean", ""));
                        save();
                        refresh();
                        status.setText("Eski liste geri geldi.");
                    }));
        }
        item(list, dialog, "⭐  Favoriler başta: aç / kapat", this::toggleFavoritesFirst);
        item(list, dialog, "🗑  Tüm kanalları sil",
                () -> confirm("Bütün kanal listesi silinsin mi?", () -> {
                    if (scanning) {
                        toast("Önce aramayı durdur");
                        return;
                    }
                    channels.clear();
                    save();
                    refresh();
                    status.setText("Liste silindi.");
                }));

        section(list, "TKGS");
        item(list, dialog, "🛰  TKGS ile listeyi güncelle", this::startTkgs);
        item(list, dialog, "🔁  Haftalık kontrol: " + (preferences().getBoolean("tkgsAuto", true)
                ? "açık" : "kapalı"), () -> {
            boolean on = !preferences().getBoolean("tkgsAuto", true);
            preferences().edit().putBoolean("tkgsAuto", on).apply();
            toast(on ? "Haftalık kontrol açık" : "Haftalık kontrol kapalı");
        });
        if (!preferences().getString("beforeTkgs", "").isEmpty()) {
            item(list, dialog, "↩  TKGS öncesi listeye dön",
                    () -> confirm("TKGS'den önceki liste geri gelsin mi?", () -> {
                        if (scanning) {
                            toast("Önce aramayı durdur");
                            return;
                        }
                        loadChannels(preferences().getString("beforeTkgs", ""));
                        save();
                        refresh();
                        status.setText("Eski liste geri geldi.");
                    }));
        }

        section(list, "SIRALAMA");
        item(list, dialog, "🇹🇷  Ulusal kanallar başa", () -> {
            Comparator<Channel> national = Comparator.comparingInt(c -> nationalRank(c.name));
            // ayni kanalin HD olani once gelir
            sort(national.thenComparingInt(c -> c.name.contains("HD") ? 0 : 1));
        });
        item(list, dialog, "⬇  A'dan Z'ye", () -> sort(byName()));
        item(list, dialog, "⬆  Z'den A'ya", () -> sort(byName().reversed()));
        item(list, dialog, "📶  Frekansa göre", () -> {
            Comparator<Channel> byFrequency = Comparator.comparingInt(c -> c.frequency);
            sort(byFrequency.thenComparing(byName()));
        });

        section(list, "KUMANDA BAĞLANTISI");
        item(list, dialog, "🔗  Bluetooth kumanda bağla", () -> {
            try {
                startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION));
            } catch (RuntimeException e) {
                toast("Ayarlardan Bluetooth'u aç");
            }
        });
        item(list, dialog, "🎮  Bağlı kumandalar", this::showDevices);
        item(list, dialog, "🧪  Tuş testi", this::testKeys);
        item(list, dialog, "❓  Kumanda tuşları", this::showKeys);

        section(list, "YEDEK");
        item(list, dialog, "💾  Listeyi yedekle",
                () -> openFile(Intent.ACTION_CREATE_DOCUMENT, REQUEST_BACKUP));
        item(list, dialog, "📂  Yedekten yükle", () -> {
            if (scanning) {
                toast("Önce aramayı durdur");
            } else {
                openFile(Intent.ACTION_OPEN_DOCUMENT, REQUEST_RESTORE);
            }
        });

        section(list, "LOGOLAR");
        item(list, dialog, "🖼  Toplu logo ekle", this::explainLogos);

        section(list, "GÖRÜNTÜ");
        item(list, dialog, "📻  Radyo ekranını dene", this::tryRadioScreen);
        item(list, dialog, "🎨  Radyo görünümünü değiştir", this::nextRadioStyle);
        item(list, dialog, "🔠  Büyük yazı: aç / kapat", this::toggleBigText);
        item(list, dialog, "↔  Görüntü boyutu", this::chooseSize);
        item(list, dialog, "🗗  Küçük pencerede izle", this::smallWindow);
        item(list, dialog, "⇄  Önceki kanala dön", this::playPrevious);

        section(list, "ÇOCUK KİLİDİ");
        item(list, dialog, "🔒  Kilit şifresi belirle / değiştir", this::changePin);

        section(list, "CİHAZ");
        item(list, dialog, "⚡  Tuner'ı hazırla", this::start);
        item(list, dialog, "⛶  Tam ekran", () -> setFullScreen(true));
        item(list, dialog, "✖  Menüyü kapat", () -> { });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        dialog.setContentView(scroll);
        dialog.show();
        dialog.getWindow().setLayout(
                Math.min(dp(420), getResources().getDisplayMetrics().widthPixels),
                WindowManager.LayoutParams.MATCH_PARENT);
        dialog.getWindow().setGravity(Gravity.END);
    }

    private void section(LinearLayout list, String name) {
        TextView header = label(name, 13, ACCENT);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setLetterSpacing(0.1f);
        header.setPadding(dp(4), dp(14), 0, dp(2));
        list.addView(header);
    }

    private void item(LinearLayout list, Dialog dialog, String text, Runnable action) {
        Button button = styledButton(text);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setOnClickListener(v -> {
            dialog.dismiss();
            action.run();
        });
        LinearLayout.LayoutParams size = gapAbove();
        size.topMargin = dp(6);
        list.addView(button, size);
    }

    // Tablete bagli kumanda ve klavyeler
    private void showDevices() {
        StringBuilder names = new StringBuilder();
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device != null && !device.isVirtual()
                    && (device.getSources() & (InputDevice.SOURCE_DPAD
                    | InputDevice.SOURCE_KEYBOARD | InputDevice.SOURCE_GAMEPAD)) != 0) {
                names.append("• ").append(device.getName()).append('\n');
            }
        }
        // Tabletin kendi ses tuslari da bu listede gorunebilir
        new AlertDialog.Builder(this)
                .setTitle("Tuşlu aygıtlar")
                .setMessage(names.length() == 0 ? "Kumanda bulunamadı." : names.toString())
                .setPositiveButton("Tamam", null)
                .show();
    }

    // Basilan kumanda tusunun adini gosterir
    private void testKeys() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Tuş testi")
                .setMessage("Kumandada bir tuşa bas.\nKapatmak için ekrandaki Kapat'a dokun.")
                .setPositiveButton("Kapat", null)
                .create();
        dialog.setOnKeyListener((d, code, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                dialog.setMessage("Basılan tuş:\n" + KeyEvent.keyCodeToString(code));
            }
            return code != KeyEvent.KEYCODE_BACK;
        });
        dialog.show();
    }

    private void showKeys() {
        new AlertDialog.Builder(this)
                .setTitle("Kumanda tuşları")
                .setMessage("Kumandayı tabletin Bluetooth ayarlarından eşleştir.\n\n"
                        + "Yukarı / Aşağı: listede gez\n"
                        + "OK: kanalı aç, tekrar OK: tam ekran\n"
                        + "OK basılı tut: kanal ayarları\n"
                        + "Tam ekranda Yukarı / Aşağı: kanal değiştir\n"
                        + "Tam ekranda OK: listeye dön\n"
                        + "CH+ / CH-: kanal değiştir\n"
                        + "Rakamlar: kanal numarasına git\n"
                        + "Son kanal tuşu: önceki kanal\n"
                        + "Menü tuşu: menü")
                .setPositiveButton("Tamam", null)
                .show();
    }

    private void showChannelMenu(Channel c) {
        String[] items = {
                "İzle", "Yukarı taşı", "Aşağı taşı", "Sıra numarasına taşı",
                "Adını değiştir", "Sil", "Logo ekle / değiştir", "Logoyu kaldır",
                "Favorilere ekle / çıkar", "Kilitle / kilidi aç", "Gizle / göster"
        };
        new AlertDialog.Builder(this)
                .setTitle(c.name)
                .setItems(items, (dialog, which) -> {
                    int index = channels.indexOf(c);
                    if (which == 0) {
                        play(c);
                    } else if (which == 1) {
                        move(c, index - 1);
                    } else if (which == 2) {
                        move(c, index + 1);
                    } else if (which == 3) {
                        ask("Yeni sıra numarası", String.valueOf(index + 1),
                                InputType.TYPE_CLASS_NUMBER, text -> {
                            try {
                                move(c, Integer.parseInt(text) - 1);
                            } catch (NumberFormatException e) {
                                toast("Sayı yaz");
                            }
                        });
                    } else if (which == 4) {
                        ask("Yeni ad", c.name, InputType.TYPE_CLASS_TEXT, text -> {
                            // '|' kayit ayiracidir, isimde olamaz
                            String name = text.replace("|", " ").trim();
                            if (!name.isEmpty()) {
                                // logo yeni ada tasinir
                                File old = logoFile(c.name);
                                if (old.exists() && !old.renameTo(logoFile(name))) {
                                    toast("Logo taşınamadı");
                                }
                                logos.clear();
                                c.name = name;
                                save();
                                refresh();
                            }
                        });
                    } else if (which == 6) {
                        chooseLogo(c);
                    } else if (which == 7) {
                        removeLogo(c.name);
                    } else if (which == 8) {
                        toggleFavorite(c);
                    } else if (which == 9) {
                        toggleLock(c);
                    } else if (which == 10) {
                        toggleHidden(c);
                    } else {
                        confirm(c.name + " silinsin mi?", () -> {
                            channels.remove(c);
                            save();
                            refresh();
                        });
                    }
                })
                .show();
    }

    private void move(Channel c, int position) {
        channels.remove(c);
        channels.add(Math.max(0, Math.min(position, channels.size())), c);
        save();
        refresh();
    }

    private void sort(Comparator<Channel> order) {
        channels.sort(order);
        save();
        refresh();
    }

    private Comparator<Channel> byName() {
        Collator collator = Collator.getInstance(TURKISH);
        return (a, b) -> collator.compare(a.name, b.name);
    }

    private interface TextResult {
        void accept(String text);
    }

    private void ask(String title, String value, int type, TextResult result) {
        EditText input = new EditText(this);
        input.setInputType(type);
        input.setText(value);
        input.selectAll();
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(input)
                .setPositiveButton("Tamam",
                        (dialog, which) -> result.accept(input.getText().toString()))
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void confirm(String question, Runnable action) {
        new AlertDialog.Builder(this)
                .setMessage(question)
                .setPositiveButton("Evet", (dialog, which) -> action.run())
                .setNegativeButton("Hayır", null)
                .show();
    }

    // Yedek dosyasi icin Android'in dosya secicisini acar
    private void openFile(String action, int request) {
        Intent intent = new Intent(action);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        if (request == REQUEST_BACKUP) {
            intent.putExtra(Intent.EXTRA_TITLE, "uydutv-kanallar.txt");
        }
        startActivityForResult(intent, request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQUEST_VOICE) {
            List<String> heard = data == null ? null
                    : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (result == RESULT_OK && heard != null && !heard.isEmpty()) {
                openSpoken(heard);
            }
            return;
        }
        // Birden fazla resim secilince adresler getClipData icinde gelir
        if (request == REQUEST_LOGOS && result == RESULT_OK && data != null) {
            List<Uri> pictures = new ArrayList<>();
            ClipData many = data.getClipData();
            if (many != null) {
                for (int i = 0; i < many.getItemCount(); i++) {
                    pictures.add(many.getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                pictures.add(data.getData());
            }
            addLogos(pictures);
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        try {
            if (request == REQUEST_TIMED) {
                addTimed(uri);
            } else if (request == REQUEST_RECORD) {
                startRecording(uri);
            } else if (request == REQUEST_OLD_RECORD) {
                rememberRecording(uri);
                showRecordings();
            } else if (request == REQUEST_LOGO) {
                if (logoName != null) {
                    saveLogo(uri, logoName);
                }
            } else if (request == REQUEST_BACKUP) {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    String text = channelText();
                    if (verticalWorks()) {
                        text += VERTICAL_LINE + preferences().getInt("vertical", 0) + "\n";
                    }
                    for (String key : favorites()) {
                        text += FAVORITE_LINE + key + "\n";
                    }
                    for (String key : locked()) {
                        text += LOCK_LINE + key + "\n";
                    }
                    for (String key : hidden()) {
                        text += HIDDEN_LINE + key + "\n";
                    }
                    out.write(text.getBytes(StandardCharsets.UTF_8));
                    int count = backupLogos(out);
                    status.setText(channels.size() + " kanal, " + count + " logo yedeklendi.");
                }
            } else if (request == REQUEST_RESTORE) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    byte[] buffer = new byte[4096];
                    int length;
                    while ((length = in.read(buffer)) > 0) {
                        bytes.write(buffer, 0, length);
                    }
                }
                String text = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
                boolean valid = false;
                for (String line : text.split("\n")) {
                    valid |= Channel.parse(line) != null;
                }
                if (!valid) {
                    status.setText("Bu dosyada kanal listesi yok.");
                    return;
                }
                replaceList(text);
                restoreVertical(text);
                restoreFavorites(text);
                restoreLocks(text);
                restoreHidden(text);
                int count = restoreLogos(text);
                refresh();
                status.setText(channels.size() + " kanal, " + count + " logo yüklendi.");
            }
        } catch (IOException e) {
            status.setText("Dosya hatası: " + e.getMessage());
        }
    }

    // Yeni listeyi koyar, daha once ogrenilen servis numaralarini tasir
    private void replaceList(String text) {
        List<Channel> before = new ArrayList<>(channels);
        loadChannels(text);
        for (Channel c : channels) {
            if (!c.listed || c.service != 0) {
                continue;
            }
            for (int i = 0; i < before.size(); i++) {
                Channel old = before.get(i);
                if (old.service != 0 && old.type == c.type && sameBroadcast(old, c)) {
                    c.service = old.service;
                    c.pmt = old.pmt;
                    // anahtar degismesin: favoriler ve kilitler kalsin
                    c.listed = old.listed;
                    before.remove(i);
                    break;
                }
            }
        }
        save();
    }

    private void loadBuiltInList() {
        confirm("Kanal listesi Türksat listesiyle değişsin mi? "
                + "Listede olmayan kanallar silinir.", () -> {
            if (scanning) {
                toast("Önce aramayı durdur");
                return;
            }
            replaceList(String.join("\n", TurksatList.LINES));
            refresh();
            status.setText(channels.size() + " kanal yüklendi  •  liste tarihi "
                    + TurksatList.DATE);
        });
    }

    private void restoreVertical(String text) {
        for (String line : text.split("\n")) {
            if (line.startsWith(VERTICAL_LINE)) {
                try {
                    int method = Integer.parseInt(line.substring(VERTICAL_LINE.length()).trim());
                    preferences().edit().putInt("vertical", method).apply();
                    if (ready) {
                        worker.execute(() -> setVertical(method));
                    }
                } catch (NumberFormatException e) {
                    toast("Dikey ayarı okunamadı");
                }
            }
        }
    }

    private void hideKeyboard() {
        InputMethodManager keyboard =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(root.getWindowToken(), 0);
    }

    private void setFullScreen(boolean full) {
        fullScreen = full;
        // Tam ekranda yan doner, listeye donunce eski yonune gelir
        setRequestedOrientation(full ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : startPortrait ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        if (full) {
            hideKeyboard();
        }
        controls.setVisibility(full ? View.GONE : View.VISIBLE);
        handler.removeCallbacks(hideBar);
        bar.setVisibility(View.GONE);
        if (!full) {
            banner.setVisibility(View.GONE);
        } else if (current() != null) {
            showBanner(current());
        }
        root.setBackgroundColor(full ? Color.BLACK : BACKGROUND);

        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController bars = getWindow().getInsetsController();
            if (full) {
                bars.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                bars.hide(WindowInsets.Type.systemBars());
            } else {
                bars.show(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(full
                    ? View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    : View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    @Override
    public void onBackPressed() {
        if (fullScreen) {
            setFullScreen(false);
        } else {
            super.onBackPressed();
        }
    }

    private void copyFirmware(String name) throws IOException {
        File folder = new File(getFilesDir(), "firmware");
        folder.mkdirs();
        try (InputStream in = getAssets().open(name);
             OutputStream out = new FileOutputStream(new File(folder, name))) {
            byte[] buffer = new byte[4096];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
        }
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(receiver);
        handler.removeCallbacks(openTyped);
        handler.removeCallbacks(hideBanner);
        handler.removeCallbacks(hideBar);
        handler.removeCallbacks(watch);
        handler.removeCallbacks(remind);
        if (reminderDialog != null) {
            reminderDialog.dismiss();
        }
        handler.removeCallbacks(sleep);
        if (signalDialog != null) {
            signalDialog.dismiss();
            stopSignal();
        }
        if (isFinishing()) {
            recording = false;
        }
        stopRequested = true;
        endTimeshift();
        if (leveller != null) {
            leveller.release();
        }
        player.release();
        super.onDestroy();
    }
}
