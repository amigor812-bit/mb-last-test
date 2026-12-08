package dev.drift.launcher;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Voice assistant: say (or type) a command, Drift does it and answers. Russian and English.
 *
 * Recognition uses the system SpeechRecognizer when the phone has a recognition service. Phones
 * without Google services often have none, so the fallback is the system voice-input dialog, and
 * when that is missing too the sheet says so and the text field still works. Drift only receives
 * the recognised text. Commands are matched locally: no account, no network of its own.
 *
 * Everything is created lazily: opening the home screen costs nothing until the assistant is used.
 */
final class VoiceAssistant {
    interface Host {
        void launchApp(String key);

        String labelOf(String key);

        void goHome();

        void goBack();

        void openDriftSettings();

        void openActionsMenu();

        /** The theme was changed: reload colours now. */
        void themeChanged();

        /** One of AssistantSheet.IDLE / LISTENING / THINKING / SPEAKING. */
        void onState(int state);

        /** What was heard (partial results arrive here too). */
        void onHeard(String text);

        /** The answer to show (and that is spoken when speech is available). */
        void onReply(String text);
    }

    static final int REQ_AUDIO = 4201;
    static final int REQ_SPEECH = 4202;

    private final Activity act;
    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, String> aliases = new HashMap<>();
    private final Random random = new Random();

    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady;
    private boolean ttsFailed;
    private String pendingSpeech;
    private boolean listening;
    private boolean torchOn;

    VoiceAssistant(Activity activity, Host host) {
        this.act = activity;
        this.host = host;
        fillAliases();
    }

    private Locale locale() {
        return act.getResources().getConfiguration().getLocales().get(0);
    }

    private String str(int res, Object... args) {
        return args.length == 0 ? act.getString(res) : act.getString(res, args);
    }

    // ---- listening -------------------------------------------------------------

    /** Orb tapped: start (or cancel) one round of listening. */
    void toggle() {
        if (listening) {
            cancel();
            host.onState(AssistantSheet.IDLE);
            return;
        }
        stopSpeaking();
        if (act.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            act.requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            return;
        }
        start();
    }

    void onPermissionResult(int requestCode, int[] grantResults) {
        if (requestCode != REQ_AUDIO) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            start();
        } else {
            answer(R.string.va_no_mic_perm, false);
        }
    }

    /** Result of the system voice-input dialog (fallback path). */
    void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_SPEECH) return;
        listening = false;
        if (resultCode == Activity.RESULT_OK && data != null) {
            handleAll(data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS));
        } else {
            host.onState(AssistantSheet.IDLE);
        }
    }

    /** Typed or tapped command: same path as a spoken one. */
    void runText(String text) {
        cancel();
        stopSpeaking();
        ArrayList<String> one = new ArrayList<>();
        one.add(text);
        handleAll(one);
    }

    private void start() {
        boolean available;
        try {
            available = SpeechRecognizer.isRecognitionAvailable(act);
        } catch (RuntimeException e) {
            available = false;
        }
        if (available) {
            startRecognizer();
        } else {
            startSystemDialog();
        }
    }

    private Intent recognizerIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale().toLanguageTag());
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, str(R.string.va_state_listening));
        return i;
    }

    private void startRecognizer() {
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(act);
                recognizer.setRecognitionListener(new Listener());
            }
            listening = true;
            host.onHeard("");
            host.onState(AssistantSheet.LISTENING);
            recognizer.startListening(recognizerIntent());
        } catch (RuntimeException e) {
            listening = false;
            startSystemDialog();
        }
    }

    private void startSystemDialog() {
        try {
            listening = true;
            host.onState(AssistantSheet.LISTENING);
            act.startActivityForResult(recognizerIntent(), REQ_SPEECH);
        } catch (ActivityNotFoundException | SecurityException e) {
            listening = false;
            answer(R.string.va_no_speech, false);
        }
    }

    void cancel() {
        listening = false;
        if (recognizer != null) {
            try {
                recognizer.cancel();
            } catch (RuntimeException ignored) {
                // already stopped
            }
        }
    }

    void destroy() {
        cancel();
        if (recognizer != null) {
            try {
                recognizer.destroy();
            } catch (RuntimeException ignored) {
                // nothing to do
            }
            recognizer = null;
        }
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (RuntimeException ignored) {
                // nothing to do
            }
            tts = null;
        }
        main.removeCallbacksAndMessages(null);
        if (torchOn) setTorch(false);
    }

    private final class Listener implements RecognitionListener {
        @Override public void onReadyForSpeech(Bundle params) {}

        @Override public void onBeginningOfSpeech() {}

        @Override public void onRmsChanged(float rmsdB) {}

        @Override public void onBufferReceived(byte[] buffer) {}

        @Override public void onEndOfSpeech() {
            if (listening) host.onState(AssistantSheet.THINKING);
        }

        @Override public void onPartialResults(Bundle partialResults) {
            ArrayList<String> p = partialResults == null ? null
                : partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (p != null && !p.isEmpty()) host.onHeard(p.get(0));
        }

        @Override public void onEvent(int eventType, Bundle params) {}

        @Override public void onError(int error) {
            listening = false;
            switch (error) {
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                    answer(R.string.va_didnt_catch, false);
                    break;
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                    answer(R.string.va_no_mic_perm, false);
                    break;
                case SpeechRecognizer.ERROR_NETWORK:
                case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                case SpeechRecognizer.ERROR_SERVER:
                    answer(R.string.va_need_internet, false);
                    break;
                default:
                    // Service present but unusable (common without Google services): use the dialog.
                    if (recognizer != null) {
                        try {
                            recognizer.destroy();
                        } catch (RuntimeException ignored) {
                            // nothing to do
                        }
                        recognizer = null;
                    }
                    startSystemDialog();
                    break;
            }
        }

        @Override public void onResults(Bundle results) {
            listening = false;
            handleAll(results == null ? null
                : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
        }
    }

    // ---- commands --------------------------------------------------------------

    private void handleAll(ArrayList<String> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            answer(R.string.va_didnt_catch, false);
            return;
        }
        host.onHeard(candidates.get(0));
        host.onState(AssistantSheet.THINKING);
        // Try every hypothesis from the recognizer, best first.
        for (String c : candidates) {
            if (handle(c)) return;
        }
        answer(R.string.va_not_understood, true, candidates.get(0));
    }

    /** True when the phrase was understood and carried out. */
    private boolean handle(String raw) {
        String t = strip(normalize(raw));
        if (t.isEmpty()) return false;

        if (themeCommand(t)) return true;
        String target = openTarget(t);
        if (target != null) {
            if (system(target)) return true;
            return openApp(target);
        }
        if (system(t)) return true;
        // A bare app name ("youtube") is taken as "open youtube".
        return t.split(" ").length <= 3 && openApp(t);
    }

    private boolean themeCommand(String t) {
        if (has(t, "следующая тема", "смени тему", "сменить тему", "поменяй тему", "другая тема",
            "next theme", "change theme", "switch theme")) {
            return setTheme(OmarchyTheme.step(OmarchyTheme.current(act), 1));
        }
        if (has(t, "предыдущая тема", "previous theme", "prev theme")) {
            return setTheme(OmarchyTheme.step(OmarchyTheme.current(act), -1));
        }
        if (has(t, "случайная тема", "random theme")) {
            OmarchyTheme cur = OmarchyTheme.current(act);
            OmarchyTheme pick = cur;
            for (int i = 0; i < 8 && pick == cur; i++) {
                pick = OmarchyTheme.ALL[random.nextInt(OmarchyTheme.ALL.length)];
            }
            return setTheme(pick);
        }
        if (has(t, "светлая тема", "light theme")) return setTheme(OmarchyTheme.byId("catppuccin-latte"));
        if (has(t, "темная тема", "dark theme")) return setTheme(OmarchyTheme.byId("tokyo-night"));
        if (has(t, "список тем", "какие темы", "какие есть темы", "list themes", "list of themes", "show themes")
            || is(t, "темы", "themes")) {
            StringBuilder sb = new StringBuilder();
            for (OmarchyTheme th : OmarchyTheme.ALL) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(th.name);
            }
            answer(R.string.va_theme_list, true, sb.toString());
            return true;
        }
        String[] verbs = {"включи тему ", "поставь тему ", "установи тему ", "примени тему ", "тема ",
            "set theme ", "apply theme ", "use theme ", "switch to theme ", "theme "};
        for (String v : verbs) {
            if (t.startsWith(v)) {
                String name = t.substring(v.length()).trim();
                OmarchyTheme th = OmarchyTheme.find(name);
                if (th == null) {
                    answer(R.string.va_theme_unknown, true, name);
                    return true;
                }
                return setTheme(th);
            }
        }
        return false;
    }

    private boolean setTheme(OmarchyTheme th) {
        if (th == null) return false;
        th.apply(act);
        host.themeChanged();
        answer(R.string.va_theme_set, true, th.name);
        return true;
    }

    /** System-level commands. Matching is deliberately strict so app names are not hijacked. */
    private boolean system(String t) {
        if (has(t, "фонар", "flashlight", "torch")) {
            boolean off = has(t, "выключ", "погас", "off");
            setTorch(!off);
            answer(off ? R.string.va_flash_off : R.string.va_flash_on, true);
            return true;
        }
        if (has(t, "быстрые настройки", "quick settings")) {
            return action(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, R.string.va_quick_settings);
        }
        if (has(t, "уведомлен", "шторк", "notification")) {
            return action(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, R.string.va_notifications);
        }
        if (has(t, "недавн", "последние приложения", "многозадачн", "recent apps", "recents", "overview")) {
            return action(AccessibilityService.GLOBAL_ACTION_RECENTS, R.string.va_recents);
        }
        if (has(t, "заблокир", "блокировка экрана", "lock screen") || word(t, "lock")) {
            return action(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, R.string.va_locking);
        }
        if (has(t, "скриншот", "снимок экрана", "screenshot")) {
            return action(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, R.string.va_screenshot);
        }
        if (is(t, "назад", "back", "вернись")) {
            host.goBack();
            answer(R.string.va_ok, false);
            return true;
        }
        if (is(t, "домой", "home", "на главную", "рабочий стол", "go home")) {
            host.goHome();
            answer(R.string.va_home, false);
            return true;
        }
        if (is(t, "громче", "louder", "volume up", "прибавь звук", "увеличь громкость")) {
            return volume(AudioManager.ADJUST_RAISE);
        }
        if (is(t, "тише", "quieter", "volume down", "убавь звук", "уменьши громкость")) {
            return volume(AudioManager.ADJUST_LOWER);
        }
        if (has(t, "который час", "сколько времени", "what time", "current time") || is(t, "время", "time")) {
            String now = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale()).format(new Date());
            answer(R.string.va_time, true, now);
            return true;
        }
        if (has(t, "вай фай", "вайфай", "wifi", "wi fi")) {
            return panel(new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), R.string.va_wifi);
        }
        if (has(t, "блютус", "блютуз", "bluetooth")) {
            return panel(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), R.string.va_bluetooth);
        }
        if (has(t, "настройки drift", "настройки дрифт", "drift settings")) {
            host.openDriftSettings();
            return true;
        }
        if (is(t, "настройки", "settings")) {
            return panel(new Intent(Settings.ACTION_SETTINGS), R.string.va_settings);
        }
        if (has(t, "что ты умеешь", "помощь", "what can you do", "help")) {
            answer(R.string.va_help, true);
            return true;
        }
        if (is(t, "привет", "hello", "hi")) {
            answer(R.string.va_hello, true);
            return true;
        }
        if (has(t, "меню действий", "actions menu")) {
            host.openActionsMenu();
            return true;
        }
        return false;
    }

    private boolean openApp(String name) {
        // Russian endings ("камеру" -> "камер") are dropped as a fallback so "камера" still matches.
        String s1 = name.length() >= 5 ? name.substring(0, name.length() - 1) : null;
        String s2 = name.length() >= 6 ? name.substring(0, name.length() - 2) : null;
        String[] tries = {name, aliases.get(name), s1, s2};
        for (String q : tries) {
            if (q == null || q.isEmpty()) continue;
            if (launchFirst(q)) return true;
        }
        // Several words: try the longest word ("the youtube app" -> "youtube").
        String best = null;
        for (String w : name.split(" ")) {
            if (best == null || w.length() > best.length()) best = w;
        }
        if (best != null && !best.equals(name) && best.length() >= 3) {
            String a = aliases.get(best);
            return launchFirst(a != null ? a : best);
        }
        return false;
    }

    private boolean launchFirst(String query) {
        String[] found = Native.searchApps(query);
        if (found == null || found.length == 0) return false;
        answer(R.string.va_opening, true, host.labelOf(found[0]));
        host.launchApp(found[0]);
        return true;
    }

    private boolean action(int globalAction, int spoken) {
        if (ThumbService.globalAction(globalAction)) {
            answer(spoken, false);
        } else {
            answer(R.string.va_need_service, true);
            try {
                act.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (ActivityNotFoundException ignored) {
                // nothing more to offer
            }
        }
        return true;
    }

    private boolean panel(Intent i, int spoken) {
        try {
            act.startActivity(i);
            answer(spoken, false);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private boolean volume(int direction) {
        AudioManager am = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return false;
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        answer(R.string.va_ok, false);
        return true;
    }

    private void setTorch(boolean on) {
        try {
            CameraManager cm = (CameraManager) act.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(flash) && facing != null
                    && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cm.setTorchMode(id, on);
                    torchOn = on;
                    return;
                }
            }
            host.onReply(str(R.string.va_no_flashlight));
        } catch (CameraAccessException | IllegalArgumentException | SecurityException e) {
            host.onReply(str(R.string.va_flash_fail));
        }
    }

    // ---- replies and speech ----------------------------------------------------

    /** Shows the answer in the sheet and, when asked, speaks it. */
    private void answer(int res, boolean speak, Object... args) {
        String text = str(res, args);
        host.onReply(text);
        if (speak) {
            speak(text);
        } else {
            host.onState(AssistantSheet.IDLE);
        }
    }

    private void speak(String text) {
        if (ttsFailed) {
            host.onState(AssistantSheet.IDLE);
            return;
        }
        if (tts == null) {
            pendingSpeech = text;
            try {
                tts = new TextToSpeech(act.getApplicationContext(), status -> main.post(() -> {
                    if (tts == null) return;
                    if (status != TextToSpeech.SUCCESS) {
                        ttsFailed = true;
                        pendingSpeech = null;
                        host.onState(AssistantSheet.IDLE);
                        return;
                    }
                    ttsReady = true;
                    try {
                        tts.setLanguage(locale());
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override public void onStart(String utteranceId) {
                                main.post(() -> host.onState(AssistantSheet.SPEAKING));
                            }

                            @Override public void onDone(String utteranceId) {
                                main.post(() -> host.onState(AssistantSheet.IDLE));
                            }

                            @Override @SuppressWarnings("deprecation") public void onError(String utteranceId) {
                                main.post(() -> host.onState(AssistantSheet.IDLE));
                            }
                        });
                    } catch (RuntimeException ignored) {
                        // keep the engine defaults
                    }
                    String p = pendingSpeech;
                    pendingSpeech = null;
                    if (p != null) say(p);
                }));
            } catch (RuntimeException e) {
                tts = null;
                ttsFailed = true;
                host.onState(AssistantSheet.IDLE);
            }
            return;
        }
        if (!ttsReady) {
            pendingSpeech = text; // engine still starting: speak when it is ready
            return;
        }
        say(text);
    }

    private void say(String text) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "drift-voice");
        } catch (RuntimeException e) {
            host.onState(AssistantSheet.IDLE);
        }
    }

    private void stopSpeaking() {
        pendingSpeech = null;
        if (tts != null && ttsReady) {
            try {
                tts.stop();
            } catch (RuntimeException ignored) {
                // nothing to stop
            }
        }
    }

    // ---- text helpers ----------------------------------------------------------

    private static String normalize(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c == '\u0451') c = '\u0435'; // ё -> е
            sb.append(Character.isLetterOrDigit(c) ? c : ' ');
        }
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    /** Drops a leading address like "hey drift" / "окей дрифт" / "пожалуйста". */
    private static String strip(String t) {
        String[] lead = {"hey drift ", "ok drift ", "okay drift ", "эй дрифт ", "окей дрифт ", "ок дрифт ",
            "привет дрифт ", "дрифт ", "drift ", "пожалуйста ", "please "};
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String l : lead) {
                if (t.startsWith(l)) {
                    t = t.substring(l.length());
                    changed = true;
                }
            }
        }
        for (String tail : new String[] {" пожалуйста", " please"}) {
            if (t.endsWith(tail)) t = t.substring(0, t.length() - tail.length());
        }
        if (t.equals("дрифт") || t.equals("drift")) return "";
        return t.trim();
    }

    /** The part after "open"/"открой"/... or null when the phrase is not an open request. */
    private static String openTarget(String t) {
        String[] verbs = {"открой ", "открыть ", "запусти ", "запустить ", "включи ", "open ", "launch ", "start ", "run "};
        for (String v : verbs) {
            if (t.startsWith(v)) {
                String rest = t.substring(v.length()).trim();
                for (String junk : new String[] {"приложение ", "программу ", "app ", "the ", "my "}) {
                    if (rest.startsWith(junk)) rest = rest.substring(junk.length()).trim();
                }
                return rest.isEmpty() ? null : rest;
            }
        }
        return null;
    }

    private static boolean has(String t, String... needles) {
        for (String n : needles) {
            if (t.contains(n)) return true;
        }
        return false;
    }

    private static boolean is(String t, String... exact) {
        for (String e : exact) {
            if (t.equals(e)) return true;
        }
        return false;
    }

    private static boolean word(String t, String w) {
        return (" " + t + " ").contains(" " + w + " ");
    }

    /** Spoken (Cyrillic) names -> the label most apps use. Search is by the app's own label. */
    private void fillAliases() {
        String[][] a = {
            {"ютуб", "youtube"}, {"телеграм", "telegram"}, {"телега", "telegram"}, {"ватсап", "whatsapp"},
            {"вацап", "whatsapp"}, {"вотсап", "whatsapp"}, {"хром", "chrome"}, {"гугл", "google"},
            {"вк", "vk"}, {"вконтакте", "vk"}, {"инстаграм", "instagram"}, {"инста", "instagram"},
            {"тикток", "tiktok"}, {"тик ток", "tiktok"}, {"спотифай", "spotify"}, {"нетфликс", "netflix"},
            {"фейсбук", "facebook"}, {"твиттер", "twitter"}, {"дискорд", "discord"}, {"зум", "zoom"},
            {"яндекс", "yandex"}, {"алиэкспресс", "aliexpress"}, {"озон", "ozon"}, {"авито", "avito"},
            {"камера", "camera"}, {"камеру", "camera"}, {"галерея", "gallery"}, {"галерею", "gallery"},
            {"калькулятор", "calculator"}, {"часы", "clock"}, {"контакты", "contacts"},
            {"телефон", "phone"}, {"сообщения", "messages"}, {"браузер", "browser"}, {"карты", "maps"},
            {"почта", "mail"}, {"музыка", "music"}, {"заметки", "notes"}, {"календарь", "calendar"},
            {"файлы", "files"}, {"погода", "weather"}
        };
        for (String[] p : a) aliases.put(p[0], p[1]);
    }
}
