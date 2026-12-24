# COS17 Fluid Fill (vibecode)

LSPosed-модуль для ColorOS 17 (`com.android.systemui`).

> **Это вайбкод-проект.** Код написан ИИ (OpenCode / Savant), без гарантий.
> Использовать на свой страх и риск.

## Что делает

- Fluid Cloud: при долгом нажатии на развёрнутую карточку фон меню-клона
  раскрывается круговой заливкой из центра карточки, а не появляется
  сплошным цветом за один кадр (`OplusCustomRowCloner`).
- Ускорение и оживление сворачивания капсулы при свайпе в бок
  (`CapsuleSeizeTweak`, сцена `CAPSULE_SEIZE`).

## Статус

WIP. Круговой ревил проверен, хук сворачивания капсулы ждёт загрузки
плагина SystemUI (`SystemUIPlugin.apk`) в процессе.

## Сборка

```bash
./build.sh
```

Без Gradle: aapt2 / javac / d8 / apksigner.

## Установка

- Root + LSPosed-совместимый фреймворк (Vector).
- Scope: `com.android.systemui`.
