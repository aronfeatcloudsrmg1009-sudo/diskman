sed -i 's/fun TransportButton(text: String, color: Color) {/fun TransportButton(text: String, color: Color, onClick: () -> Unit = {}) {/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i 's/.clickable { onMenuSelected(item) }/.clickable { onClick() }/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i 's/.clickable { onClick() },/.clickable { onClick() },/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
