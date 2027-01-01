package com.masterresponde.app;

import android.Manifest;
import android.app.Notification;
import android.content.ClipData;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.MediaStore;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * PROTÓTIPO DE TESTE (branch feature/teste-banner-gatilho).
 *
 * Valida o ponto crítico da integração master-banner + master-responde:
 * revendedor manda o gatilho exato "banner" no WhatsApp Business e recebe
 * as imagens mais recentes geradas pelo master-banner na própria conversa.
 *
 * Isolamento / segurança:
 * - Desligado por padrão (KEY_ENABLED). Desligado, nada aqui roda e as
 *   regras normais seguem exatamente como antes.
 * - Ligado, o gatilho exato "banner" é atendido pelo teste ANTES das
 *   regras; se existir regra do usuário com o mesmo gatilho, ela volta a
 *   valer assim que o interruptor for desligado.
 * - Cooldown por contato evita loop/repetição.
 * - Qualquer falha vira diagnóstico + texto curto pro contato (só com o
 *   teste ligado); nunca lança exceção pro fluxo de regras.
 */
public class BannerTriggerTest {

    public static final String KEY_ENABLED = "banner_trigger_test_enabled";
    public static final String KEY_PHONE_OVERRIDE = "banner_trigger_test_phone";
    public static final String KEY_DIAGNOSTIC = "banner_trigger_test_diagnostic";
    public static final String KEY_DIAGNOSTIC_TIME = "banner_trigger_test_diagnostic_time";

    public static final String TRIGGER = "banner";

    private static final long COOLDOWN_MS = 60_000L;
    private static final int MAX_IMAGES = 10;
    // Janela pra agrupar capa+páginas da mesma geração quando o nome do
    // arquivo não traz o carimbo de data/hora do master-banner.
    private static final long BATCH_WINDOW_MS = 5 * 60_000L;

    private BannerTriggerTest() {
    }

    public static boolean isEnabled(SharedPreferences prefs) {
        return prefs != null && prefs.getBoolean(KEY_ENABLED, false);
    }

    /** Gatilho exato, sem acento/caixa/espaços nas pontas. */
    public static boolean matchesTrigger(String incoming) {
        return TRIGGER.equals(normalize(incoming));
    }

    /**
     * Tenta atender o gatilho. Retorna a mensagem de texto que deve ser
     * respondida ao contato em caso de falha/cooldown, ou null quando o
     * envio de imagens foi disparado (ou quando nada deve ser dito).
     * Nunca lança exceção.
     */
    public static String handle(
            Context context,
            Notification notification,
            String senderRaw,
            String contactKey,
            SharedPreferences prefs
    ) {
        try {
            long now = System.currentTimeMillis();
            String cooldownKey = "banner_trigger_test_last_" + safe(contactKey);
            long last = prefs.getLong(cooldownKey, 0L);
            if (now - last < COOLDOWN_MS) {
                recordDiagnostic(context, "COOLDOWN: pedido repetido do mesmo contato ignorado");
                return null;
            }
            prefs.edit().putLong(cooldownKey, now).apply();

            if (!hasImagePermission(context)) {
                recordDiagnostic(context, "FALHA: sem permissão de acesso às fotos (Configurações > Teste banner)");
                return "Teste banner: falta permitir o acesso às fotos no MASTER RESPONDE.";
            }

            List<Uri> images = latestBannerImages(context);
            if (images.isEmpty()) {
                recordDiagnostic(context, "FALHA: nenhuma imagem do master-banner encontrada na galeria "
                        + "(Pictures/Master Banner ou nome master-banner-*.png)");
                return "Teste banner: não encontrei banners gerados. Gere no MASTER BANNER "
                        + "salvando na pasta Pictures/Master Banner e tente de novo.";
            }

            PhoneResult phone = resolvePhone(notification, senderRaw, prefs);
            if (phone.digits == null) {
                recordDiagnostic(context, "FALHA: não identifiquei o número do remetente "
                        + "(título da notificação é nome, sem número). "
                        + "Preencha o número de teste nas Configurações.");
                return "Teste banner: não identifiquei seu número. "
                        + "Preencha o número de teste nas Configurações do MASTER RESPONDE.";
            }

            String targetPackage = whatsappPackage(context);
            if (targetPackage == null) {
                recordDiagnostic(context, "FALHA: WhatsApp não instalado");
                return "Teste banner: WhatsApp não encontrado neste aparelho.";
            }

            Intent intent = buildShareIntent(context, images, targetPackage, phone.digits);

            // Arma a janela do serviço de acessibilidade ANTES de abrir o
            // WhatsApp: só nessa janela ele pode tocar em "enviar".
            BannerSendAccessibilityService.arm(targetPackage);
            wakeScreen(context);
            context.startActivity(intent);

            recordDiagnostic(context, "DISPARADO: " + images.size() + " imagem(ns) para ***"
                    + last4(phone.digits) + " (origem do número: " + phone.source
                    + ", app: " + targetPackage + "). Aguardando toque em enviar.");
            return null;
        } catch (Throwable t) {
            recordDiagnostic(context, "FALHA: " + t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : " - " + t.getMessage()));
            return "Teste banner: deu erro aqui (" + t.getClass().getSimpleName() + ").";
        }
    }

    // ------------------------------------------------------------------
    // Imagens mais recentes do master-banner (galeria / MediaStore)
    // ------------------------------------------------------------------

    /**
     * O master-banner gera em Pictures/Master Banner e move pra pasta
     * escolhida pelo usuário (SAF), apagando o original. Se a pasta
     * escolhida for pública (ex.: Pictures/Master Banner), os arquivos
     * finais aparecem na galeria como master-banner-AAAAMMDD-HHMMSS-N.png.
     * Pasta privada de outro app não é acessível — por isso o teste pede
     * a pasta pública Pictures/Master Banner.
     */
    public static List<Uri> latestBannerImages(Context context) {
        List<ImageRow> rows = new ArrayList<>();
        Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED
        };
        // RELATIVE_PATH só existe do Android 10 (API 29) pra cima.
        String selection;
        String[] args;
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            selection = MediaStore.Images.Media.DISPLAY_NAME + " LIKE ?"
                    + " OR " + MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?";
            args = new String[]{"master-banner-%", "%Master Banner%"};
        } else {
            selection = MediaStore.Images.Media.DISPLAY_NAME + " LIKE ?";
            args = new String[]{"master-banner-%"};
        }
        String sort = MediaStore.Images.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = context.getContentResolver()
                .query(collection, projection, selection, args, sort)) {
            if (cursor == null) return new ArrayList<>();
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
            int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME);
            int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED);
            while (cursor.moveToNext() && rows.size() < 60) {
                long id = cursor.getLong(idCol);
                String name = cursor.getString(nameCol);
                long addedSec = cursor.getLong(dateCol);
                rows.add(new ImageRow(
                        ContentUris.withAppendedId(collection, id),
                        name == null ? "" : name,
                        addedSec * 1000L));
            }
        } catch (Throwable ignored) {
            return new ArrayList<>();
        }

        if (rows.isEmpty()) return new ArrayList<>();

        // Agrupa a geração mais recente: mesmo carimbo no nome
        // (master-banner-20270101-193000-1.png) ou janela de tempo.
        ImageRow newest = rows.get(0);
        String stamp = stampOf(newest.name);
        List<ImageRow> batch = new ArrayList<>();
        for (ImageRow row : rows) {
            boolean sameBatch = stamp != null
                    ? stamp.equals(stampOf(row.name))
                    : Math.abs(newest.addedMs - row.addedMs) <= BATCH_WINDOW_MS;
            if (sameBatch) batch.add(row);
            if (batch.size() >= MAX_IMAGES) break;
        }

        // Capa primeiro: ordena pelo nome (…-1, …-2, …) e depois data.
        Collections.sort(batch, new Comparator<ImageRow>() {
            @Override
            public int compare(ImageRow a, ImageRow b) {
                int byName = a.name.compareTo(b.name);
                if (byName != 0) return byName;
                return Long.compare(a.addedMs, b.addedMs);
            }
        });

        List<Uri> uris = new ArrayList<>();
        for (ImageRow row : batch) uris.add(row.uri);
        return uris;
    }

    private static String stampOf(String name) {
        // master-banner-20270101-193000-3.png -> 20270101-193000
        if (name == null) return null;
        String[] parts = name.split("-");
        if (parts.length >= 5 && "master".equals(parts[0]) && "banner".equals(parts[1])
                && parts[2].length() == 8 && parts[3].length() == 6) {
            return parts[2] + "-" + parts[3];
        }
        return null;
    }

    private static class ImageRow {
        final Uri uri;
        final String name;
        final long addedMs;

        ImageRow(Uri uri, String name, long addedMs) {
            this.uri = uri;
            this.name = name;
            this.addedMs = addedMs;
        }
    }

    public static boolean hasImagePermission(Context context) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            return context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)
                    == PackageManager.PERMISSION_GRANTED;
        }
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            return context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Número do remetente
    // ------------------------------------------------------------------

    private static class PhoneResult {
        final String digits;
        final String source;

        PhoneResult(String digits, String source) {
            this.digits = digits;
            this.source = source;
        }
    }

    /**
     * A notificação do WhatsApp Business nem sempre traz o número: com
     * contato salvo, o título é o nome. Tentamos, nesta ordem: número de
     * teste configurado, shortcutId da conversa, chave do Person do
     * MessagingStyle e título em formato de telefone.
     */
    private static PhoneResult resolvePhone(
            Notification notification,
            String senderRaw,
            SharedPreferences prefs
    ) {
        String override = normalizePhone(prefs.getString(KEY_PHONE_OVERRIDE, ""));
        if (override != null) return new PhoneResult(override, "número de teste configurado");

        if (notification != null) {
            String fromShortcut = phoneFromJidLike(notification.getShortcutId());
            if (fromShortcut != null) return new PhoneResult(fromShortcut, "shortcutId da conversa");
        }

        String fromSender = phoneFromJidLike(senderRaw);
        if (fromSender != null) return new PhoneResult(fromSender, "remetente da notificação");

        if (notification != null && notification.extras != null) {
            CharSequence title = notification.extras
                    .getCharSequence(Notification.EXTRA_TITLE);
            if (title != null && looksLikePhone(title.toString())) {
                String fromTitle = normalizePhone(title.toString());
                if (fromTitle != null) return new PhoneResult(fromTitle, "título da notificação");
            }
        }

        return new PhoneResult(null, "nenhuma");
    }

    private static String phoneFromJidLike(String value) {
        if (value == null) return null;
        String v = value.trim();
        int at = v.indexOf('@');
        if (at > 0) {
            String before = v.substring(0, at);
            String digits = before.replaceAll("\\D", "");
            // jid de grupo tem hífen e é mais longo; só aceitamos pessoa.
            if (!before.contains("-") && digits.length() >= 10 && digits.length() <= 15) {
                return normalizePhone(digits);
            }
            return null;
        }
        if (looksLikePhone(v)) return normalizePhone(v);
        return null;
    }

    private static boolean looksLikePhone(String value) {
        if (value == null) return false;
        String v = value.trim();
        if (v.isEmpty()) return false;
        // Só dígitos e sinais de telefone; nome de contato não passa.
        if (!v.matches("[+0-9][0-9\\s()\\-]*")) return false;
        String digits = v.replaceAll("\\D", "");
        return digits.length() >= 10 && digits.length() <= 15;
    }

    /** Normaliza pra dígitos com DDI; 10/11 dígitos ganham o 55 do Brasil. */
    public static String normalizePhone(String value) {
        if (value == null) return null;
        String digits = value.replaceAll("\\D", "");
        if (digits.startsWith("00")) digits = digits.substring(2);
        if (digits.length() == 10 || digits.length() == 11) digits = "55" + digits;
        if (digits.length() < 12 || digits.length() > 15) return null;
        return digits;
    }

    // ------------------------------------------------------------------
    // Intent de compartilhamento direcionado (mesmo mecanismo do botão
    // "ENVIAR ÚLTIMOS BANNERS PELO WHATSAPP" do master-banner, com o
    // extra "jid" pra mirar na conversa do remetente)
    // ------------------------------------------------------------------

    private static Intent buildShareIntent(
            Context context,
            List<Uri> images,
            String targetPackage,
            String phoneDigits
    ) {
        Intent intent;
        if (images.size() == 1) {
            intent = new Intent(Intent.ACTION_SEND);
            intent.setType("image/*");
            intent.putExtra(Intent.EXTRA_STREAM, images.get(0));
        } else {
            intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
            intent.setType("image/*");
            intent.putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM, new ArrayList<>(images));
        }
        intent.setPackage(targetPackage);
        // Extra não oficial do WhatsApp: abre direto na conversa do número
        // com as imagens anexadas, na tela de confirmação de envio.
        intent.putExtra("jid", phoneDigits + "@s.whatsapp.net");

        ClipData clip = ClipData.newUri(
                context.getContentResolver(), "Master Banner", images.get(0));
        for (int i = 1; i < images.size(); i++) {
            clip.addItem(new ClipData.Item(images.get(i)));
        }
        intent.setClipData(clip);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    private static String whatsappPackage(Context context) {
        // O gatilho só chega pelo WhatsApp Business (único pacote que o
        // NotificationAccessService processa); comum é só reserva.
        if (isInstalled(context, "com.whatsapp.w4b")) return "com.whatsapp.w4b";
        if (isInstalled(context, "com.whatsapp")) return "com.whatsapp";
        return null;
    }

    private static boolean isInstalled(Context context, String pkg) {
        try {
            context.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void wakeScreen(Context context) {
        try {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm == null || pm.isInteractive()) return;
            @SuppressWarnings("deprecation")
            PowerManager.WakeLock lock = pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                            | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "masterresponde:banner-trigger-test");
            lock.acquire(30_000L);
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------
    // Diagnóstico (mostrado na tela de Configurações)
    // ------------------------------------------------------------------

    public static void recordDiagnostic(Context context, String value) {
        try {
            context.getSharedPreferences("master_responde", Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_DIAGNOSTIC, value)
                    .putLong(KEY_DIAGNOSTIC_TIME, System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private static String safe(String value) {
        return value == null ? "unknown" : value.replaceAll("[^A-Za-z0-9_\\-]", "_");
    }

    private static String last4(String digits) {
        return digits.length() <= 4 ? digits : digits.substring(digits.length() - 4);
    }
}
