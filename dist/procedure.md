# Recréer le jar et le zip Windows

Cette procédure produit deux fichiers à partir du code de la branche courante :

- `dist/UTube-<version>.jar` : l'appli et JavaFX dans un seul jar (demande Java 21 ou plus sur la machine).
- `dist/UTube-<version>-windows.zip` : le même jar accompagné de son propre Java 21. Rien à installer sur la machine cible.

Le zip et le jar produits ne fonctionnent que sous Windows 64 bits.

Ce fichier suffit : la procédure ne dépend d'aucun autre fichier que le code de l'appli.

## Prérequis

- Windows 64 bits et PowerShell.
- Un JDK 21 complet (pas un JRE) : il fournit `javac`, `jar`, `jdeps` et `jlink`.
- Maven.
- Une connexion internet la première fois (Maven télécharge ses plugins).

Vérifier dans PowerShell :

```powershell
java -version
mvn -version
```

Les deux commandes doivent répondre et afficher Java 21. Si l'une n'est pas reconnue, l'ajouter au `PATH` pour la fenêtre en cours (adapter les deux chemins) :

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\temurin-21.0.12.1"
$env:Path = "$env:JAVA_HOME\bin;C:\chemin\vers\apache-maven-3.9.x\bin;$env:Path"
```

## Procédure

Toutes les commandes se lancent dans la même fenêtre PowerShell, à la racine du dépôt, sur la branche à livrer.

### 1. Choisir le nom de version

```powershell
$version = "V3"
```

### 2. Compiler l'appli et récupérer ses bibliothèques

```powershell
mvn clean compile dependency:copy-dependencies "-DincludeScope=runtime"
```

La commande doit finir par `BUILD SUCCESS`. Elle crée `target\classes` (l'appli) et `target\dependency` (JavaFX et toute autre bibliothèque du `pom.xml`). Les tests ne sont pas lancés.

### 3. Créer le lanceur

Le lanceur est le point d'entrée du jar : sans argument il lance le client, avec `server [port]` il lance le serveur.

Avant de coller le bloc, comparer ses quatre dernières instructions (sous le commentaire `Same wiring as UTubeServerLauncher`) avec `src\main\java\server\main\UTubeServerLauncher.java`. Seule différence attendue : la dernière ligne est `start(port)` dans le bloc et `start()` dans le code. Si le démarrage du serveur a changé autrement, reporter le changement dans le bloc.

```powershell
New-Item -ItemType Directory -Force target\launcher\jarlauncher | Out-Null
@'
package jarlauncher;

import server.communication.CommServerController;
import server.data.DataServerCore;
import server.main.UTubeServerLauncher;

/**
 * Entry point of the runnable jar.
 * It must not extend javafx.application.Application: a main class that does
 * cannot be started from a plain jar ("JavaFX runtime components are missing").
 * No argument: starts the client. "server": starts the server on its default port.
 * "server <port>": starts the server on the given port.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("server")) {
            client.main.UTubeApplication.main(args);
            return;
        }
        if (args.length == 1) {
            UTubeServerLauncher.main(new String[0]);
            return;
        }
        int port;
        try {
            port = Integer.parseInt(args[1].strip());
        } catch (NumberFormatException e) {
            port = -1;
        }
        if (port < 1 || port > 65535) {
            System.err.println("Port invalide : " + args[1] + " (attendu : un entier entre 1 et 65535)");
            System.exit(2);
        }
        // Same wiring as UTubeServerLauncher, with the port given on the command line
        CommServerController comm_controller = new CommServerController();
        DataServerCore data_controller = new DataServerCore();
        comm_controller.setInterfaceCommServerCallsDataServer(data_controller.getInterfaceForCS());
        comm_controller.start(port);
    }
}
'@ | Set-Content -Encoding ascii target\launcher\jarlauncher\Main.java
```

### 4. Rassembler le contenu du jar

```powershell
$stage = "target\dist-stage"
New-Item -ItemType Directory -Force $stage | Out-Null
Push-Location $stage
Get-ChildItem ..\dependency\*.jar | ForEach-Object { jar xf $_.FullName }
Pop-Location
Copy-Item -Recurse -Force target\classes\* $stage
Remove-Item "$stage\module-info.class", "$stage\META-INF\MANIFEST.MF", "$stage\META-INF\*.SF", "$stage\META-INF\*.RSA", "$stage\META-INF\*.DSA"
```

### 5. Compiler le lanceur et créer le jar

```powershell
javac --release 21 -encoding UTF-8 -cp $stage -d $stage target\launcher\jarlauncher\Main.java
jar --create --file "dist\UTube-$version.jar" --main-class jarlauncher.Main -C $stage .
```

### 6. Préparer le dossier du zip

```powershell
$bundle = "target\UTube-$version-windows"
New-Item -ItemType Directory -Force $bundle | Out-Null
Copy-Item "dist\UTube-$version.jar" "$bundle\UTube.jar"
Set-Content -Encoding ascii "$bundle\client.bat" '@echo off', '"%~dp0runtime\bin\java.exe" -jar "%~dp0UTube.jar" %*', 'if errorlevel 1 pause'
Set-Content -Encoding ascii "$bundle\serveur.bat" '@echo off', '"%~dp0runtime\bin\java.exe" -jar "%~dp0UTube.jar" server %*', 'if errorlevel 1 pause'
```

Les deux `.bat` lancent `UTube.jar` avec le `java.exe` du dossier `runtime` voisin, sans passer par le `PATH`.

### 7. Créer le Java embarqué

```powershell
$modules = jdeps --multi-release 21 --ignore-missing-deps --print-module-deps "dist\UTube-$version.jar"
jlink --add-modules "$modules,java.se,jdk.charsets,jdk.crypto.ec,jdk.localedata" "--include-locales=fr,en" --strip-debug --no-header-files --no-man-pages --compress zip-6 --output "$bundle\runtime"
```

### 8. Créer le zip

```powershell
Compress-Archive -Path $bundle -DestinationPath "dist\UTube-$version-windows.zip" -Force
```

### 9. Tester le zip

Dans le zip extrait, double-cliquer sur `serveur.bat` : la console doit afficher `Listening on 0.0.0.0/0.0.0.0:9000`. Double-cliquer ensuite sur `client.bat` : la fenêtre UTube doit s'ouvrir.

Pour tester l'appli, le client a besoin de l'adresse du serveur : sur la machine du serveur, lancer `ipconfig` et relever la ligne « Adresse IPv4 ». La saisir dans le champ « Adresse IP du serveur » de l'écran de connexion, avec le port 9000.

L'avertissement `Unsupported JavaFX configuration: classes were loaded from 'unnamed module'` est normal.
