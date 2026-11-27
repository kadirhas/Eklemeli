package suffixchain.engine

/** A hand-made Turkish pack, small enough to check every count by hand. */
object TinyPack {
    val entries: List<PackEntry> = listOf(
        entry("yap", "yap", 1000),
        entry("yap|Fut", "yapacak", 300),
        entry("yap|Fut|A3pl", "yapacaklar", 80),
        entry("yap|Fut|A1sg", "yapacağım", 120),
        entry("yap|Fut|Past", "yapacaktı", 30),
        entry("yap|Fut|Past|A1sg", "yapacaktım", 40),
        entry("yap|Aor", "yapar", 250),
        entry("yap|Past", "yaptı", 400),
        entry("yap|Past|A1sg", "yaptım", 350),
        entry("yapı", "yapı", 90),
        entry("kitap", "kitap", 500),
        entry("kitap|Acc", "kitabı", 200),
        entry("ışık", "ışık", 60),
        entry("ışık|Acc", "ışığı", 20),
        entry("yüz#Noun", "yüz", 70),
        entry("yüz#Verb", "yüz", 50),
        entry("yüz#Verb|Past", "yüzdü", 10),
    )

    fun pack(): LanguagePack = LanguagePack.of("tr", entries)

    private fun entry(key: String, surface: String, count: Long): PackEntry {
        val parts = key.split('|')
        return PackEntry(parts[0], parts.drop(1), surface, count)
    }
}
