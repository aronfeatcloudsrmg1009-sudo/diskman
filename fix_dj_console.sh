sed -i '70i \    var activeMenuA by remember { mutableStateOf<String?>(null) }' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i '71i \    var activeMenuB by remember { mutableStateOf<String?>(null) }' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i '72i \    val pitchA by viewModel.deckA_Pitch.collectAsState()' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i '73i \    val pitchB by viewModel.deckB_Pitch.collectAsState()' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
