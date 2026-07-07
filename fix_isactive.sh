sed -i 's/while(isActive)/while(true)/g' app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt
sed -i '/import kotlinx.coroutines.isActive/d' app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt
