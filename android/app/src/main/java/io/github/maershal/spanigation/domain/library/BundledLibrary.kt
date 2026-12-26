package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import kotlinx.coroutines.flow.Flow

/**
 * The packs that come with the starter deck in a new installation, in the order they are stored. They were imported
 * and approved on the owner's phone, at the owner's word, on 2026-12-23. Those of 2026-12-24 have a
 * report and the owner's word from that day. As with [APPROVED_STARTER_DECK], never copy a new hash here just to
 * make a test pass: a changed or a new pack needs a report and the owner's consent first.
 */
val APPROVED_LIBRARY = listOf(
    PackRelease("miejsca-w-rankingu-1-35", "08b6860120aacd70fece39f5e49b1756b13919ce397fdd056ffc87747a2dfd0b"),
    PackRelease("czasowniki-25-presente", "9c8fb9be63f461130ba5411b825e22dcdd31227fb428f0eafcc06d859f79e945"),
    PackRelease("czasowniki-25-indefinido", "4c888459d8c646ed0ec303b72905a5b057701ef526bcd9429ebb6c47e1459563"),
    PackRelease("czasowniki-25-imperfecto", "814980e67639557d03f95ac1f4b237f569fc30e175e407f5f8eeaf3253c40a99"),
    PackRelease("czasowniki-25-perfecto", "c0927673e3f61bbd2ce73d41f740ba2dcb44d18508d8356fae4126c24e6a9746"),
    PackRelease("czasowniki-26-35-presente", "c593132744be8387989e9052ed7db0e598b6534125695bda82c2bfc645c9cf8b"),
    PackRelease("czasowniki-26-35-indefinido", "7dc2beb97d0f760c7ba72816995c230717b07a3d738f8ea34dd075a7b9cd351d"),
    PackRelease("czasowniki-26-35-imperfecto", "abb6e969ba37e57780da51b79ed66c9bfdacbd5fa95448bd4cda4948df27c672"),
    PackRelease("czasowniki-26-35-perfecto", "3a05af16145f57818206f3af9d159a79184fd423f6e55c0f4df7c98c63d1982b"),
    PackRelease("czasowniki-36-105-presente", "d1e766dd70fac7cc8ad4cd129f6db6db05ab6cb3123bb2f6b62097e74892f163"),
    PackRelease("czasowniki-36-105-indefinido", "03cb3772f30c887434cea217f1f26e29b253b5efba601a3d467befab6a2cf69b"),
    PackRelease("czasowniki-36-105-imperfecto", "8def979e8b97cfffd5fac7217430f5e590536e959c1d40befc663857ff28065b"),
    PackRelease("czasowniki-36-105-perfecto", "930ce8d82d44395bd6d41e14f741d652a2f2c9924f54c0b516e4ed7f5b0b9dc1"),
    PackRelease("czasowniki-106-400-presente", "b6b4b40e5373623c2c0707348014bd43a7eb5632b92638fc5dce1cd3ac08753f"),
    PackRelease("czasowniki-106-400-indefinido", "2b4710a01f721ad8d0bc16f6200b3fcc7df27fa1695e2b946ccc4d2bbfc7ac03"),
    PackRelease("czasowniki-106-400-imperfecto", "8e34fbfdd7ccd9d19060246660bc0cbc3df40a7f35d99358797bc5d2c311c472"),
    PackRelease("czasowniki-106-400-perfecto", "456756e5069ed0d990dd1092486a0b63c23b639181fcb6c1ec4c93e03c02c582"),
    PackRelease("czasowniki-1-400-futuro", "e9b7443707fd06ca01d5b0091654a5ff4aef434d722d23962d884c70e972abf1"),
    PackRelease("czasowniki-1-400-rozkazy", "1cd781c12faa916292910b305192f41ea74b7b80c4c293de69c282ac801ec440"),
    PackRelease("granada-01", "8f897a189ca9ee677f9df6aef1b2d15b6aad136a8e56d1151097b5ec2a36f57b"),
    PackRelease("czasowniki-401-430", "157efbe9750abe92024b7cf647798ffd4407000a281883da1ca14c4c647575bb"),
    PackRelease("zdania-01", "a0b413e8ba0462c5e680dcabc150400ff909a20e14672aba16cadc1ac8a4b777"),
    PackRelease("zdania-02", "6d12815adf991ac5c77d880be43a9bc97fbdd5c7ed2b11cb736795ed671cbfc0"),
    // Approved in the project thread on 2026-12-24, with five forms of the subjunctive and of prohibitions.
    PackRelease("grammar-quiz-01", "1384c20838f7fe137775b540fc5fa96684824177cf4b5fe75deb78d6fbe0aeb9"),
    PackRelease("objasnienia-form-nieregularnych", "17db9abaa4ebb07a99c02e16999134014ba15feb6258de0a751f7ba26ed1816d"),
    PackRelease("rozkazy-nie-dotyczy", "36a35b2e726b3ac02126871ef9369997bd4428840e4c44aedd74f9dd9a8e2560"),
    // Four more tenses for 400 verbs, chosen by the owner on 2026-12-24 as the first of three waves.
    PackRelease("czasowniki-1-400-pluscuamperfecto", "f56351189b4e0e0888dcc0b1d3acd7c783b568642ee892cea40da587236c7099"),
    PackRelease("czasowniki-1-400-condicional", "a7029a688e2022f4b71438fd052d3084f904ff80319cfff8fa18d0b6169aea14"),
    PackRelease("czasowniki-1-400-zakazy", "9a3cea2a1d78e6e1ec683429e2cb97117cd168e162b1700adf451f6aeaa34472"),
    PackRelease("czasowniki-1-400-subjuntivo-presente", "b7e444929ea36de7360da408e7cef1ddf219e7b8f6faf7dc933059eedb57fa97"),
    // Example sentences: one for each of the first six tenses of a verb. The owner read the first pack and let the rest in without reading them.
    PackRelease("przyklady-1-25", "bd840a42df5567a67061c2dd9e89b29a13ecc86e62b1fdb81ebd3ffa5448bde8"),
    PackRelease("przyklady-26-100", "b1bbaf6a56b86825458c092b0bbb3c5016ea535cecf40875aaac3f2c2e275697"),
    PackRelease("przyklady-101-200", "651a9b6d95b44fd84c8e11599478f022f062f9df9d1abd1aecb543051b4f35f0"),
    PackRelease("przyklady-201-300", "745b230c0be53ae93e5efb050da9e46e7898d5e8a92a6f2432846bdb0a9134f0"),
    PackRelease("przyklady-301-400", "668f264953366123c9f7d52e9784d6c0005b0df1747cfd0e81458dce41156e43"),
    // On 2026-12-26 the owner ordered 550 verbs with sentences in every tense and let them in after the checker's report alone.
    PackRelease("czasowniki-401-430-kolejne-czasy", "02368a1e6581c868eec56cbfb2fda6504ef8b77d5b3fb4ad6961d2991e04b539"),
    PackRelease("czasowniki-431-550", "dba9d3d453bbf9e627ef19d8e40227d8e45b38d3a7f453a4f5f56c3585c5bb73"),
    PackRelease("przyklady-1-100-nowsze-czasy", "f70dcffefab8a067d3390c39a1994eeb7c31b784f905be513ed6b7234a4e738c"),
    PackRelease("przyklady-401-430", "68f0f6bfbb682730c116bab41d4bb332fb95c50f77ac0c45a055b9ee36ecc304"),
    PackRelease("przyklady-431-550", "00730f19052ac125e162a23e1fcbf93874210780b5592b17ce576cfd5f0ccbed"),
    PackRelease("zdania-03", "5de206bbe3a53f5d2838f38d9d3cf1beccad53506d9fb8a92d0215f8daede13a"),
    // The round "W zdaniu": 134 of the example sentences with new explanations, approved by the owner on 2026-12-25.
    PackRelease("w-zdaniu-01", "f8e132b63629553ecf87f74e074fa8e8dfe3c40e1b1af84f4972e9b5fcae74f6"),
    // The same day: the four later tenses for the other 300 of the first 400 verbs, on the owner's order and on the same terms.
    PackRelease("przyklady-101-400-nowsze-czasy", "c7ee0444862706245b9a4429b314cbf7d36c9f8d4c14e2794d0092917734530c"),
    // Six more tenses and constructions for all 550 verbs, ordered by the owner on 2026-12-26 as the second of three waves.
    PackRelease("czasowniki-1-400-ir-a", "d81b22acf9458a12c0e53fb174e5584ed876396d7cdaae0a578e3f4ef7272a82"),
    PackRelease("czasowniki-1-400-acabar-de", "fd4474cfcaf96066f5aed4fddfd5e9bf9a58e1fb614cf0f084e0b6d7f3e0b27a"),
    PackRelease("czasowniki-1-400-gerundio", "44f40febaf83eaa7fbfb594566303b849c2d7294d3988868e2af4d7158d1641d"),
    PackRelease("czasowniki-1-400-estar-gerundio", "698ef5f13d149b30d95fc115d6c620caa2baf6906ff631677770fcf65e7411c7"),
    PackRelease("czasowniki-1-400-participio", "7751fd7ef9f955fe5be4918f167639f104a05bd0302bfd1c285a8c2125d5630b"),
    PackRelease("czasowniki-1-400-subjuntivo-imperfecto", "45a82f6f17f4c394bd623e88faf402e3a7b24fcbb78c0ad97dc826d6aaaff896"),
    PackRelease("czasowniki-401-550-kolejne-czasy", "4b2f0825f8554ca94560fc150498a960668976635404c81cc938e86869429b1d"),
    // The same day: sentences for the six newest tenses and constructions, for the 200 most frequent verbs, again on the owner's order.
    PackRelease("przyklady-1-200-najnowsze-czasy", "381235ef123519ab0bb07174ff88c03048b2bc27712bf7087bc85b21f570d068"),
    PackRelease("zdania-04", "e4deb88c3a365b4627df7dcf494c7bce54d990ec859b2d24d2686e4e7a125e87"),
)

/** Approved packs that come with the app but are not in the library, e.g. because it is older than they are. */
interface BundledPacks {
    /**
     * In the order in which they depend on each other. Empty until the files have been looked through, and for an empty
     * library. A release is left out while its draft waits for a decision, once the draft was rejected, and as long as
     * the release is in force. Nothing here changes the library: that takes [PackImport].
     */
    val availableUpdates: Flow<List<PackRelease>>

    /** The text of [release] for [PackImport.check]. Throws [java.io.IOException] unless it is that very release. */
    suspend fun read(release: PackRelease): String

    /** What the pack calls itself, only to show it on a list. Null when the file cannot be read. */
    suspend fun titlePl(release: PackRelease): String?
}

/**
 * Joins packs that repeat each other's verbs, so that every record is stored once. A record that comes back with
 * another text is a mistake in the packs and throws [IllegalStateException].
 */
class PackJoiner {
    private val verbs = HashMap<String, Verb>()
    private val forms = HashMap<String, VerbForm>()
    private val notes = HashMap<String, CategoryNote>()
    private val builds = HashMap<String, FormBuild>()
    private val gaps = HashMap<String, NotApplicable>()
    private val examples = HashMap<String, VerbExample>()

    /** What a later pack may refer to. It grows with every [add]. */
    val known = KnownContent(verbs, forms)

    /** [content] has only the new records of a pack. [ranks] are places for verbs that came earlier without one. */
    class Addition(val content: ContentPack, val ranks: Map<String, Int>)

    fun add(pack: ContentPack): Addition {
        val ranks = HashMap<String, Int>()
        val newVerbs = pack.verbs.filter { verb ->
            val stored = verbs[verb.id]
            val rank = verb.rank
            // A pack without a place does not say that the verb has none.
            check(stored == null || stored.copy(rank = null) == verb.copy(rank = null)) { "Another ${verb.id}" }
            check(stored?.rank == null || rank == null || stored.rank == rank) { "Another place of ${verb.id}" }
            if (stored != null && stored.rank == null && rank != null) ranks[verb.id] = rank
            if (stored == null || verb.id in ranks) verbs[verb.id] = verb
            stored == null
        }
        val content = pack.copy(
            verbs = newVerbs,
            forms = pack.forms.filter { forms.isNew(it.id, it) },
            notes = pack.notes.filter { notes.isNew(it.category.code, it) },
            builds = pack.builds.filter { builds.isNew("${it.formId} ${it.answer}", it) },
            notApplicable = pack.notApplicable.filter { gaps.isNew(it.slot.formId, it) },
            examples = pack.examples.filter { examples.isNew(it.id, it) },
        )
        return Addition(content, ranks)
    }

    private fun <T : Any> MutableMap<String, T>.isNew(id: String, record: T): Boolean {
        val stored = getOrPut(id) { record }
        check(stored == record) { "Another $id" }
        return stored === record
    }
}
