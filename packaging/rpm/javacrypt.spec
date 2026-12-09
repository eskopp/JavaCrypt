Name:           javacrypt
Version:        @VERSION@
Release:        1%{?dist}
Summary:        Command-line tool for file encryption with AES-256-GCM and RSA-3072
License:        MIT
URL:            https://javacrypt.erikskopp.de
Source0:        JavaCrypt-jdk17.jar
Source1:        LICENSE
Source2:        Readme.md
BuildArch:      noarch
# The epoch 1 is part of the Java packages of Fedora. Without it the condition would also match older versions.
Requires:       java-headless >= 1:17

%description
JavaCrypt encrypts and decrypts files with AES-256-GCM and RSA-3072 and
generates the keys. It is a demo, not a tool to protect real data.

%prep
%setup -q -c -T
cp %{SOURCE1} %{SOURCE2} .

%install
install -Dm0644 %{SOURCE0} %{buildroot}%{_datadir}/java/javacrypt.jar
install -d %{buildroot}%{_bindir}
cat > %{buildroot}%{_bindir}/javacrypt <<'LAUNCHER'
#!/bin/sh
exec java -jar /usr/share/java/javacrypt.jar "$@"
LAUNCHER
chmod 0755 %{buildroot}%{_bindir}/javacrypt

%files
%license LICENSE
%doc Readme.md
%{_bindir}/javacrypt
%{_datadir}/java/javacrypt.jar

%changelog
* Wed Dec 09 2026 Erik Skopp <info@erikskopp.de> - @VERSION@-1
- Packaged from the release jar
