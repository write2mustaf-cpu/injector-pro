package com.haqinpro.engine.analysis

import com.haqinpro.core.model.Finding
import com.haqinpro.core.model.Severity
import com.haqinpro.engine.axml.AndroidManifest

/**
 * Heuristics for known packers and signature checks. The goal is a clear warning before
 * any work is done — never a silent failure after a 30 second build.
 */
object ProtectionDetector {

    private data class Signature(
        val id: String,
        val title: String,
        val match: (String) -> Boolean,
        val detail: String,
        val severity: Severity = Severity.WARNING,
    )

    private val librarySignatures = listOf(
        Signature(
            "jiagu", "360 Jiagu (تشفير dex)",
            { name -> name.startsWith("lib/") && name.contains("libjiagu") },
            "مكتبة تشفير dex من 360 تمنع تعديل الكود قبل فك التشفير."
        ),
        Signature(
            "legu", "Tencent Legu / Shell",
            { name ->
                name.startsWith("lib/") &&
                    (name.contains("libshella") || name.contains("libshellx") || name.contains("libtup.so"))
            },
            "حماية Tencent تعيد بناء dex وقت التشغيل."
        ),
        Signature(
            "bangcle", "Bangcle (تشفير dex)",
            { name -> name.startsWith("lib/") && name.contains("libDexHelper") },
            "مكتبة DexHelper تشفّر الكود وتفكّه أثناء التشغيل."
        ),
        Signature(
            "alibaba", "Alibaba Security",
            { name -> name.startsWith("lib/") && name.contains("libmobisec") },
            "حماية علي بابا تتحقق من سلامة الحزمة."
        ),
        Signature(
            "netease", "NetEase Protect",
            { name -> name.startsWith("lib/") && (name.contains("libnesec") || name.contains("libexecmain")) },
            "حماية NetEase تمنع تشغيل نسخة معدّلة."
        ),
        Signature(
            "baidu", "Baidu Protect",
            { name -> name.startsWith("lib/") && name.contains("libbaiduprotect") },
            "حماية بايدو تتحقق من التوقيع."
        ),
        Signature(
            "ijiami", "爱加密 iJiami",
            { name -> name.startsWith("assets/") && name.contains("ijiami") },
            "حماية iJiami تشفّر الموارد والكود."
        ),
        Signature(
            "kiwi", "KiwiSec",
            { name -> name.startsWith("lib/") && name.contains("libkwscmm") },
            "حماية KiwiSec تمنع التعديل."
        ),
    )

    private val applicationSignatures = listOf(
        "com.stub.StubApp",
        "com.secneo.apkwrapper.ApplicationWrapper",
        "com.tencent.StubShell.TxAppEntry",
        "com.qihoo.util.StubApp",
        "com.legendmohe.protect.ProxyApplication",
    )

    fun detect(unpacked: UnpackedApk, manifest: AndroidManifest): List<Finding> {
        val findings = mutableListOf<Finding>()
        val names = unpacked.entries.map { it.name }

        for (signature in librarySignatures) {
            if (names.any(signature.match)) {
                findings.add(
                    Finding(
                        id = "packer-${signature.id}",
                        titleAr = signature.title,
                        detailAr = signature.detail,
                        suggestionAr = "قد لا يعمل التعديل على هذه النسخة. جرّب نسخة غير محمية، أو استخدم تطبيقاً آخر.",
                        severity = signature.severity,
                    )
                )
            }
        }

        val applicationClass = manifest.applicationClassName
        if (applicationClass != null && applicationSignatures.any { applicationClass.startsWith(it) }) {
            findings.add(
                Finding(
                    id = "packer-stub-application",
                    titleAr = "Application وسيطة (حماية)",
                    detailAr = "التطبيق يستخدم $applicationClass كطبقة تشغيل محمية.",
                    suggestionAr = "الحقن في الشاشات قد لا يعمل. جرّب تطبيقاً غير محمي.",
                    severity = Severity.BLOCKER,
                )
            )
        }

        if (names.any { it.startsWith("assets/") && it.endsWith(".dex.dat") } ||
            names.any { it.startsWith("assets/") && it.endsWith(".jar") && it.contains("dex") }
        ) {
            findings.add(
                Finding(
                    id = "packer-encrypted-dex",
                    titleAr = "dex مشفّر داخل assets",
                    detailAr = "تم العثور على كود مشفّر يُفكّ وقت التشغيل.",
                    suggestionAr = "التعديل المباشر غير ممكن على هذه النسخة.",
                    severity = Severity.BLOCKER,
                )
            )
        }

        if (names.none { it == "classes.dex" }) {
            findings.add(
                Finding(
                    id = "no-classes-dex",
                    titleAr = "لا يوجد classes.dex",
                    detailAr = "ملف dex الأساسي مفقود من الحزمة.",
                    suggestionAr = "الحزمة قد تكون مقسّمة أو محمية؛ استخدم الحزمة الكاملة.",
                    severity = Severity.BLOCKER,
                )
            )
        }

        if (names.any { it.startsWith("META-INF/") && it.endsWith(".SF") } &&
            names.any { it.contains("apkprotect") }
        ) {
            findings.add(
                Finding(
                    id = "signature-check",
                    titleAr = "تحقق من التوقيع",
                    detailAr = "توجد مؤشرات على فحص التوقيع داخل التطبيق.",
                    suggestionAr = "بعد إعادة التوقيع قد يرفض التطبيق العمل.",
                    severity = Severity.WARNING,
                )
            )
        }

        return findings
    }
}
