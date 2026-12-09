{
  description = "JavaCrypt, a command-line tool for file encryption with AES-256-GCM and RSA-3072";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { self, nixpkgs }:
    let
      systems = [
        "x86_64-linux"
        "aarch64-linux"
        "aarch64-darwin"
      ];
      forAllSystems = f: nixpkgs.lib.genAttrs systems (system: f nixpkgs.legacyPackages.${system});
      # The version comes from pom.xml, so a release needs no change in this file. It is the line after the artifactId.
      pomLines = nixpkgs.lib.splitString "\n" (builtins.readFile ./pom.xml);
      artifactLine = builtins.head (
        builtins.filter (
          i: nixpkgs.lib.hasInfix "<artifactId>javacrypt</artifactId>" (builtins.elemAt pomLines i)
        ) (builtins.genList (i: i) (builtins.length pomLines))
      );
      version = builtins.head (
        builtins.match "[[:space:]]*<version>([^<]+)</version>.*" (
          builtins.elemAt pomLines (artifactLine + 1)
        )
      );
    in
    {
      packages = forAllSystems (pkgs: rec {
        javacrypt = pkgs.stdenv.mkDerivation {
          pname = "javacrypt";
          inherit version;
          src = pkgs.lib.cleanSource self;

          nativeBuildInputs = [
            pkgs.jdk17_headless
            pkgs.makeWrapper
          ];

          # The program has no dependencies besides the JDK, so it is built with javac and jar as in the README.
          # The tests need JUnit and run in the Maven build of the CI.
          buildPhase = ''
            runHook preBuild
            mkdir classes
            javac --release 17 -d classes $(find src/main/java -name '*.java')
            printf 'Implementation-Title: javacrypt\nImplementation-Version: ${version}\n' > manifest.txt
            jar --create --file JavaCrypt.jar --manifest manifest.txt --main-class javacrypt.JavaCryptMain -C classes .
            runHook postBuild
          '';

          installPhase = ''
            runHook preInstall
            install -Dm644 JavaCrypt.jar $out/share/java/JavaCrypt.jar
            makeWrapper ${pkgs.jdk17_headless}/bin/java $out/bin/javacrypt \
              --add-flags "-jar $out/share/java/JavaCrypt.jar"
            runHook postInstall
          '';

          doInstallCheck = true;
          installCheckPhase = ''
            runHook preInstallCheck
            $out/bin/javacrypt --version | grep -F "JavaCrypt ${version}"
            dir=$(mktemp -d)
            $out/bin/javacrypt -genkeys "$dir/priv.key" "$dir/pub.key"
            echo "a short secret" > "$dir/plain.txt"
            $out/bin/javacrypt -encrypt "$dir/pub.key" "$dir/plain.txt" "$dir/plain.enc"
            $out/bin/javacrypt -decrypt "$dir/priv.key" "$dir/plain.enc" "$dir/plain.dec"
            cmp "$dir/plain.txt" "$dir/plain.dec"
            runHook postInstallCheck
          '';

          meta = {
            description = "Command-line tool for file encryption with AES-256-GCM and RSA-3072";
            homepage = "https://javacrypt.erikskopp.de";
            license = pkgs.lib.licenses.mit;
            mainProgram = "javacrypt";
          };
        };
        default = javacrypt;
      });

      apps = forAllSystems (pkgs: {
        default = {
          type = "app";
          program = "${self.packages.${pkgs.stdenv.hostPlatform.system}.default}/bin/javacrypt";
        };
      });

      checks = forAllSystems (pkgs: {
        build = self.packages.${pkgs.stdenv.hostPlatform.system}.default;
      });
    };
}
