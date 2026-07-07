sed -i '488,495c \
            if (activeMenu != null) {\n                DjMenuOverlay(\n                    activeMenu = activeMenu,\n                    isDeckA = isLeft,\n                    viewModel = viewModel,\n                    onClose = onCloseMenu\n                )\n            }\n        }' app/src/main/java/com/example/ui/components/DjConsoleSection.kt
