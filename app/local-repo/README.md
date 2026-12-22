# local-repo

A Maven repository inside the project, declared in `app/build.gradle`
(`maven { url uri("$rootDir/local-repo") }`). It holds one artifact.

## `com.android.support:support-compat:27.0.0-nonschan`

`support-compat` 27.0.0 with three classes removed:

- `android.support.v4.app.INotificationSideChannel`
- `android.support.v4.app.INotificationSideChannel$Stub`
- `android.support.v4.app.INotificationSideChannel$Stub$Proxy`

The rest of the AAR (373 classes, resources, the POM's `support-annotations` and
`android.arch.lifecycle:runtime` dependencies) is the original.

SHA-256 of the AAR: `41158b81b89abd4fb37467209a8df9ffdb10cd4e2e5a77ebe37b65b12bdb3081`.

### Why

The car island needs `android.support` (`support-v4`, `appcompat-v7`, `recyclerview-v7`) because
`aauto-sdk` binds to `android.support.v4.app.FragmentManager`; see `FRONTEIRA.md`. Those pull in
`support-compat`, which ships `INotificationSideChannel*`. `androidx.core` ships the same classes, on
purpose, for binary compatibility with the old `NotificationManagerCompat`. Both artifacts are
needed and neither depends on the other, so there is no Gradle `exclude` that removes one copy: the
build fails with a duplicate class, in every `androidx.core` version tried.

Nothing in the project uses notification side channels (there is no `NotificationListenerService`),
so the classes can go. `app/build.gradle` substitutes every resolution of
`com.android.support:support-compat` with this copy (`dependencySubstitution`).

### Rebuilding it

Take `support-compat-27.0.0.aar` from Google's Maven, delete the three classes from its
`classes.jar`, repack it, and give it the version `27.0.0-nonschan` and the POM in this folder.

## When it can go

When the car island no longer needs `android.support`, which today means when `aauto-sdk` is gone.
