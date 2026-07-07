sed -i 's/fun SidebarControls()/fun SidebarControls(onMenuSelected: (String) -> Unit)/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
sed -i 's/.clickable { }/.clickable { onMenuSelected(item) }/g' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
