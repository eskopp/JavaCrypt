#!/usr/bin/env bash
# Usage: scripts/homebrew-formula.sh <version> <jar file>
# Prints the Homebrew formula of a release. The jar must be the file of the release asset JavaCrypt-jdk17.jar.
set -euo pipefail

version="$1"
jar="$2"
sum="$(sha256sum "$jar" | cut -d' ' -f1)"

cat <<FORMULA
class Javacrypt < Formula
  desc "Command-line tool for file encryption with AES-256-GCM and RSA-3072"
  homepage "https://javacrypt.erikskopp.de"
  url "https://github.com/eskopp/JavaCrypt/releases/download/v${version}/JavaCrypt-jdk17.jar"
  version "${version}"
  sha256 "${sum}"
  license "MIT"

  depends_on :macos
  depends_on "openjdk"

  def install
    libexec.install "JavaCrypt-jdk17.jar" => "javacrypt.jar"
    # Call the JDK of Homebrew itself: write_jar_script would use a JAVA_HOME of the user instead
    (bin/"javacrypt").write_env_script Formula["openjdk"].opt_bin/"java", "-jar \"#{libexec}/javacrypt.jar\"", {}
  end

  test do
    assert_match version.to_s, shell_output("#{bin}/javacrypt --version")
  end
end
FORMULA
