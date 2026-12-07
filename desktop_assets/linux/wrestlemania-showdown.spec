%global debug_package %{nil}
%global _build_id_links none

Name:           wrestlemania-showdown
Version:        1.0.0
Release:        1
Summary:        WrestleMania Showdown - Mission Control 2D Wrestling Engine
License:        MIT
BuildArch:      x86_64

%description
Mission Control 2D Wrestling Engine desktop build.

%install
mkdir -p %{buildroot}/usr/local/bin
mkdir -p %{buildroot}/usr/share/pixmaps
mkdir -p %{buildroot}/usr/share/applications
install -m 755 %{_sourcedir}/wrestlemania-showdown %{buildroot}/usr/local/bin/wrestlemania-showdown
install -m 644 %{_sourcedir}/wrestlemania_icon.png %{buildroot}/usr/share/pixmaps/wrestlemania_icon.png
install -m 644 %{_sourcedir}/wrestlemania-showdown.desktop %{buildroot}/usr/share/applications/wrestlemania-showdown.desktop

%files
/usr/local/bin/wrestlemania-showdown
/usr/share/pixmaps/wrestlemania_icon.png
/usr/share/applications/wrestlemania-showdown.desktop
