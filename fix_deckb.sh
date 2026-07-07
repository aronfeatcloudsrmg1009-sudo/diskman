sed -i 's/activeMenu = activeMenuA,/activeMenu = activeMenuB,/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i 's/onCloseMenu = { activeMenuA = null },/onCloseMenu = { activeMenuB = null },/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
