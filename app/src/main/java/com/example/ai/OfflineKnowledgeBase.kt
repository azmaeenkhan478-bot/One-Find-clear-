package com.example.ai

/**
 * Curated on-device bidirectional English <-> Bengali dictionary, daily phrases,
 * general knowledge topics, and educational references for Offline AI Mode.
 */
object OfflineKnowledgeBase {

    data class BilingualTopic(
        val id: String,
        val keywords: List<String>,
        val englishAnswer: String,
        val bengaliAnswer: String,
        val followUpEnglish: String,
        val followUpBengali: String
    )

    val enToBnPhrases: Map<String, String> = linkedMapOf(
        "hello" to "হ্যালো / নমস্কার / আসসালামু আলাইকুম",
        "hi" to "হাই / কেমন আছেন?",
        "how are you" to "আপনি কেমন আছেন?",
        "i am fine" to "আমি ভালো আছি",
        "thank you" to "ধন্যবাদ",
        "thanks" to "ধন্যবাদ",
        "good morning" to "শুভ সকাল",
        "good afternoon" to "শুভ অপরাহ্ন",
        "good evening" to "শুভ সন্ধ্যা",
        "good night" to "শুভ রাত্রি",
        "sorry" to "দুঃখিত",
        "please" to "দয়া করে / অনুগ্রহ করে",
        "yes" to "হ্যাঁ",
        "no" to "না",
        "what is your name" to "আপনার নাম কী?",
        "my name is" to "আমার নাম",
        "i love you" to "আমি তোমাকে ভালোবাসি",
        "help me" to "আমাকে সাহায্য করুন",
        "water" to "পানি / জল",
        "food" to "খাবার",
        "book" to "বই",
        "school" to "বিদ্যালয় / স্কুল",
        "study" to "পড়াশোনা",
        "technology" to "প্রযুক্তি",
        "internet" to "ইন্টারনেট",
        "computer" to "কম্পিউটার",
        "mobile" to "মোবাইল",
        "phone" to "ফোন",
        "memory" to "স্মৃতি / মেমোরি",
        "storage" to "স্টোরেজ / সংরক্ষণ স্থান",
        "battery" to "ব্যাটারি",
        "clean" to "পরিষ্কার",
        "fast" to "দ্রুত",
        "friend" to "বন্ধু",
        "family" to "পরিবার",
        "mother" to "মা",
        "father" to "বাবা",
        "teacher" to "শিক্ষক",
        "student" to "ছাত্র / ছাত্রী",
        "time" to "সময়",
        "today" to "আজ",
        "tomorrow" to "আগামীকাল",
        "yesterday" to "গতকাল",
        "work" to "কাজ",
        "home" to "বাড়ি",
        "learn" to "শেখা",
        "english" to "ইংরেজি",
        "bengali" to "বাংলা",
        "bangla" to "বাংলা",
        "science" to "বিজ্ঞান",
        "math" to "গণিত",
        "mathematics" to "গণিত",
        "health" to "স্বাস্থ্য",
        "success" to "সাফল্য",
        "dream" to "স্বপ্ন",
        "future" to "ভবিষ্যৎ",
        "happy" to "খুশি / সুখী",
        "good" to "ভালো",
        "bad" to "খারাপ",
        "big" to "বড়",
        "small" to "ছোট",
        "open" to "খোলা",
        "close" to "বন্ধ করা",
        "where are you going" to "আপনি কোথায় যাচ্ছেন?",
        "how much is this" to "এটার দাম কত?",
        "i need help" to "আমার সাহায্য প্রয়োজন",
        "nice to meet you" to "আপনার সাথে দেখা হয়ে ভালো লাগল"
    )

    val bnToEnPhrases: Map<String, String> = enToBnPhrases.entries
        .associate { (en, bn) -> bn.substringBefore(" /").trim() to en.replaceFirstChar { it.uppercase() } } +
        mapOf(
            "হ্যালো" to "Hello",
            "কেমন আছেন" to "How are you?",
            "আমি ভালো আছি" to "I am fine",
            "ধন্যবাদ" to "Thank you",
            "শুভ সকাল" to "Good morning",
            "শুভ রাত্রি" to "Good night",
            "দুঃখিত" to "Sorry",
            "পানি" to "Water",
            "বই" to "Book",
            "প্রযুক্তি" to "Technology",
            "পড়াশোনা" to "Study",
            "সাহায্য" to "Help",
            "সময়" to "Time",
            "বন্ধু" to "Friend",
            "বাংলাদেশ" to "Bangladesh"
        )

    val topics: List<BilingualTopic> = listOf(
        BilingualTopic(
            id = "study_today",
            keywords = listOf("study today", "what should i study", "study plan", "study tips", "কী পড়ব", "পড়াশোনা"),
            englishAnswer = "Here is a focused 3-step study plan for today:\n1. Pick one core subject (e.g., Math problem-solving or Science concepts) for a 25-minute deep block.\n2. Spend 15 minutes reading and summarizing English vocabulary or grammar notes.\n3. Take a 5-minute break, then test yourself with 5 practice questions without looking at notes.",
            bengaliAnswer = "আজকের পড়াশোনার জন্য কার্যকর ৩ ধাপের পরিকল্পনা:\n১. প্রথমে ২৫ মিনিট গণিত বা বিজ্ঞানের একটি কঠিন টপিক অনুশীলন করুন।\n২. এরপর ১৫ মিনিট ইংরেজি ভোকাবুলারি ও গ্রামার লিখে প্র্যাকটিস করুন।\n৩. ৫ মিনিট বিরতির পর বই না দেখে ৫টি প্রশ্নের উত্তর নিজে নিজে যাচাই করুন।",
            followUpEnglish = "Use the Pomodoro method: 25 minutes focus + 5 minutes rest. After 4 cycles, take a 20-minute break and review key formulas before sleep.",
            followUpBengali = "পোমোডোরো পদ্ধতিতে ২৫ মিনিট মনোযোগ দিয়ে পড়ে ৫ মিনিট বিশ্রাম নিন। রাতে ঘুমানোর আগে সারাদিনের মূল পয়েন্টগুলো ৫ মিনিট রিভিশন দিন।"
        ),
        BilingualTopic(
            id = "improve_english",
            keywords = listOf("improve my english", "learn english", "speak english", "english grammar", "ইংরেজি শিখব", "ইংরেজি উন্নতি"),
            englishAnswer = "To improve your English quickly:\n1. Learn 5 new everyday words daily and use each in your own sentence.\n2. Read one short English paragraph aloud for 10 minutes to build pronunciation and fluency.\n3. Master core tenses first (Present Simple, Past Simple, Future Simple).\n4. Practice thinking in short English sentences—you can also ask me to translate phrases offline!",
            bengaliAnswer = "দ্রুত ইংরেজি উন্নত করার ৪টি কার্যকর উপায়:\n১. প্রতিদিন ৫টি নতুন শব্দ শিখে সেগুলো দিয়ে নিজে বাক্য তৈরি করুন।\n২. প্রতিদিন ১০ মিনিট ইংরেজি অনুচ্ছেদ জোরে পড়ে উচ্চারণ ও ফ্লুয়েন্সি বাড়ান।\n৩. শুরুতে মূল Tense গুলো (Present, Past, Future) ভালোভাবে আয়ত্ত করুন।\n৪. ছোট ছোট ইংরেজি বাক্যে চিন্তা করার অভ্যাস করুন—অফলাইনে আমার কাছেও অনুবাদ জানতে পারেন!",
            followUpEnglish = "Quick Grammar Tip: Use 'do/does' for Present Simple questions (e.g., 'Do you clean your phone?') and 'did' + base verb for Past Simple ('Did you scan today?').",
            followUpBengali = "ছোট গ্রামার টিপস: বর্তমান কালের প্রশ্নে do/does এবং অতীত কালের প্রশ্নে did + মূল ভার্ব (Present form) ব্যবহার হয়।"
        ),
        BilingualTopic(
            id = "technology",
            keywords = listOf("what is technology", "about technology", "define technology", "প্রযুক্তি কী", "টেকনোলজি"),
            englishAnswer = "Technology is the practical application of scientific knowledge, tools, and systems to solve human problems and make tasks faster, easier, and smarter—from smartphones and clean energy to software like One Find Clear.",
            bengaliAnswer = "প্রযুক্তি (Technology) হলো বৈজ্ঞানিক জ্ঞান, যন্ত্রপাতি ও সফটওয়্যারের বাস্তব প্রয়োগ, যা মানুষের কাজকে সহজ, দ্রুত ও নির্ভুল করে—যেমন স্মার্টফোন, কম্পিউটার, ইন্টারনেট এবং One Find Clear-এর মতো স্মার্ট অ্যাপ।",
            followUpEnglish = "Modern technology spans Information Technology (IT), Artificial Intelligence (AI), Biotechnology, Cloud Computing, and Renewable Energy.",
            followUpBengali = "আধুনিক প্রযুক্তির প্রধান শাখাগুলোর মধ্যে রয়েছে কৃত্রিম বুদ্ধিমত্তা (AI), তথ্যপ্রযুক্তি (IT), ক্লাউড কম্পিউটিং ও নবায়নযোগ্য শক্তি।"
        ),
        BilingualTopic(
            id = "internet",
            keywords = listOf("how does the internet work", "what is internet", "how internet works", "ইন্টারনেট কীভাবে", "ইন্টারনেট কী"),
            englishAnswer = "The internet works like a global postal network for digital data:\n1. Your device breaks requests into small data packets and sends them via Wi-Fi or cellular towers to your ISP.\n2. DNS translates website names (like google.com) into numeric IP addresses.\n3. Routers guide those packets over fiber-optic cables to servers, which send back web pages or AI replies in milliseconds.",
            bengaliAnswer = "ইন্টারনেট ডিজিটাল তথ্যের একটি বিশ্বব্যাপী নেটওয়ার্কের মতো কাজ করে:\n১. আপনার ফোন ডেটাকে ছোট ছোট প্যাকেটে ভাগ করে Wi-Fi বা মোবাইল টাওয়ারের মাধ্যমে ISP-তে পাঠায়।\n২. DNS ডোমেইন নামকে সংখ্যাসূচক IP ঠিকানায় রূপান্তর করে।\n৩. রাউটার ও ফাইবার-অপটিক ক্যাবলের মাধ্যমে প্যাকেট সার্ভারে পৌঁছায় এবং কয়েক মিলিসেকেন্ডেই উত্তর ফিরে আসে।",
            followUpEnglish = "Key protocols behind the internet include TCP/IP (packet delivery), DNS (address lookup), and HTTPS (encrypted secure browsing).",
            followUpBengali = "ইন্টারনেটের মূল প্রোটোকলগুলো হলো TCP/IP (ডেটা পৌঁছানো), DNS (ঠিকানা খোঁজা) এবং HTTPS (নিরাপদ এনক্রিপ্টেড যোগাযোগ)।"
        ),
        BilingualTopic(
            id = "solve_problem",
            keywords = listOf("help me solve", "solve this problem", "can you help me", "সমস্যা সমাধান"),
            englishAnswer = "Of course! I am ready to help offline. Share a math expression (like `45 * 12 + sqrt(81)`), ask for an English–Bengali translation, ask about your phone's storage/RAM/battery, or ask a study/science question.",
            bengaliAnswer = "অবশ্যই! আমি অফলাইনেই সাহায্য করতে প্রস্তুত। আপনি যেকোনো অঙ্ক (যেমন `45 * 12 + sqrt(81)`), ইংরেজি-বাংলা অনুবাদ, পড়াশোনার প্রশ্ন, কিংবা ফোনের স্টোরেজ/র‍্যাম/ব্যাটারি সম্পর্কে জিজ্ঞাসা করতে পারেন।",
            followUpEnglish = "For complex essays, coding debugging, images, PDFs, or live web info, switch to Online AI at the top whenever you have internet.",
            followUpBengali = "বড় প্রবন্ধ, কোডিং ডিবাগ, ছবি/পিডিএফ বিশ্লেষণ বা লাইভ ওয়েব তথ্যের জন্য ইন্টারনেট থাকলে উপরের Online AI বাটনে সুইচ করতে পারেন।"
        ),
        BilingualTopic(
            id = "gk_bangladesh_earth",
            keywords = listOf("capital of bangladesh", "dhaka", "solar system", "planets", "cpu", "what is ram", "what is cache", "পৃথিবী", "বাংলাদেশের রাজধানী", "র‍্যাম কী", "ক্যাশ কী"),
            englishAnswer = "Quick General Knowledge & Computing:\n• Cache: Temporary app files stored to speed up loading; clearing stale cache frees space safely without deleting your account data.\n• RAM: Fast working memory for active apps; high RAM usage slows app switching.\n• Capital of Bangladesh: Dhaka. Largest planet: Jupiter. Earth orbits the Sun once every ~365.25 days.",
            bengaliAnswer = "সাধারণ জ্ঞান ও প্রযুক্তি তথ্য:\n• Cache (ক্যাশ): অ্যাপ দ্রুত চালানোর জন্য জমা হওয়া অস্থায়ী ফাইল; ক্যাশ ক্লিয়ার করলে লগইন বা ব্যক্তিগত ডেটা নষ্ট না হয়েই জায়গা খালি হয়।\n• RAM (র‍্যাম): চলমান অ্যাপগুলোর দ্রুত কর্মক্ষেত্র।\n• বাংলাদেশের রাজধানী: ঢাকা। সৌরজগতের বৃহত্তম গ্রহ: বৃহস্পতি।",
            followUpEnglish = "Ask me any specific math, science, or phone optimization question to dig deeper!",
            followUpBengali = "বিজ্ঞান, গণিত বা ফোন অপটিমাইজেশন নিয়ে আরও নির্দিষ্ট যেকোনো প্রশ্ন করতে পারেন!"
        ),
        BilingualTopic(
            id = "app_help",
            keywords = listOf("how to clean", "app help", "cache cleaner", "accessibility", "usage access", "sd cleaner", "one find clear help", "অ্যাপ ব্যবহার", "কীভাবে পরিষ্কার"),
            englishAnswer = "One Find Clear Offline Guide:\n1. Smart Cache Cleaner: Scans apps with accumulated cache (grant Usage Access once to see exact MB/GB). Tap Clean to launch Automatic Accessibility Cleaning with the live Floating Progress Window.\n2. Storage Analyzer & SD Cleaner: View circular storage breakdown and scan SD/Downloads folders safely.\n3. RAM & Battery: Monitor live RAM sparkline, free memory, and watch battery temperature/voltage.\n4. Toolbox: Clean Junk, SHA-256 Duplicates, Large Files, Photos, Privacy permissions, and Weekly Reports.",
            bengaliAnswer = "One Find Clear ব্যবহার নির্দেশিকা:\n১. Smart Cache Cleaner: প্রথমবার Usage Access দিলে প্রতিটি অ্যাপের Cache (MB/GB) দেখাবে। Clean চাপলে Accessibility Service স্বয়ংক্রিয়ভাবে Cache পরিষ্কার করবে ও পাশে Floating Progress Window দেখাবে।\n২. Storage Analyzer ও SD Cleaner: স্টোরেজ চার্ট দেখুন এবং SD/Downloads ফোল্ডার স্ক্যান করুন।\n৩. RAM ও Battery: লাইভ র‍্যাম মনিটর ও ব্যাটারির তাপমাত্রা দেখুন।\n৪. Toolbox: Junk, ডুপ্লিকেট ফাইল, বড় ফাইল, প্রাইভেসি চেক ও সাপ্তাহিক রিপোর্ট দেখুন।",
            followUpEnglish = "Tip: If Automatic Mode prompts for Accessibility permission, enable 'One Find Clear Auto Cleaner' once in System Settings and return to auto-start.",
            followUpBengali = "টিপস: Automatic Mode-এর জন্য System Settings থেকে একবার 'One Find Clear Auto Cleaner' অন করে অ্যাপে ফিরে এলেই স্বয়ংক্রিয় ক্লিনিং শুরু হয়ে যাবে।"
        )
    )
}
