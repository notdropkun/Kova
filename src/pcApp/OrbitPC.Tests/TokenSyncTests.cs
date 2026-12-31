using System;
using System.Collections.Generic;
using System.IO;
using System.Text.Json;
using System.Xml.Linq;
using Xunit;

namespace OrbitPC.Tests;

public class TokenSyncTests
{
    private static string FindRepoRoot()
    {
        var dir = new DirectoryInfo(AppContext.BaseDirectory);
        while (dir is not null)
        {
            if (File.Exists(Path.Combine(dir.FullName, "src", "shared", "design", "beacon-tokens.json")))
            {
                return dir.FullName;
            }
            dir = dir.Parent;
        }
        throw new DirectoryNotFoundException("Could not locate src/shared/design/beacon-tokens.json from test output directory.");
    }

    private static JsonDocument LoadTokensJson(string repoRoot)
    {
        var path = Path.Combine(repoRoot, "src", "shared", "design", "beacon-tokens.json");
        return JsonDocument.Parse(File.ReadAllText(path));
    }

    private static Dictionary<string, string> LoadThemeXamlColors(string repoRoot)
    {
        var path = Path.Combine(repoRoot, "src", "pcApp", "OrbitPC", "Theme.xaml");
        var doc = XDocument.Load(path);
        XNamespace wpfx = "http://schemas.microsoft.com/winfx/2006/xaml";
        XNamespace wpf = "http://schemas.microsoft.com/winfx/2006/xaml/presentation";

        var result = new Dictionary<string, string>(StringComparer.Ordinal);
        foreach (var el in doc.Root!.Elements(wpf + "Color"))
        {
            var key = el.Attribute(wpfx + "Key")?.Value;
            if (!string.IsNullOrEmpty(key))
            {
                result[key] = el.Value.Trim();
            }
        }
        return result;
    }

    [Fact]
    public void GeneratedBrandAndSemanticTokensMatchJson()
    {
        using var doc = LoadTokensJson(FindRepoRoot());
        var root = doc.RootElement;

        var brand = root.GetProperty("brand");
        Assert.Equal(BeaconTokens.AppName, brand.GetProperty("appName").GetString());
        Assert.Equal(BeaconTokens.Developer, brand.GetProperty("developer").GetString());
        Assert.Equal(BeaconTokens.VersionLabel, brand.GetProperty("versionLabel").GetString());

        var semantic = root.GetProperty("semantic");
        Assert.Equal(BeaconTokens.SuccessHex, semantic.GetProperty("success").GetString());
        Assert.Equal(BeaconTokens.WarningHex, semantic.GetProperty("warning").GetString());
        Assert.Equal(BeaconTokens.DangerHex, semantic.GetProperty("danger").GetString());
    }

    [Fact]
    public void GeneratedDarkTokensMatchJson()
    {
        using var doc = LoadTokensJson(FindRepoRoot());
        var dark = doc.RootElement.GetProperty("dark");

        Assert.Equal(BeaconTokens.Dark.Name, dark.GetProperty("name").GetString());
        Assert.Equal(BeaconTokens.Dark.BgPrimary, dark.GetProperty("bgPrimary").GetString());
        Assert.Equal(BeaconTokens.Dark.BgElevated, dark.GetProperty("bgElevated").GetString());
        Assert.Equal(BeaconTokens.Dark.Surface, dark.GetProperty("surface").GetString());
        Assert.Equal(BeaconTokens.Dark.SurfaceMuted, dark.GetProperty("surfaceMuted").GetString());
        Assert.Equal(BeaconTokens.Dark.Primary, dark.GetProperty("primary").GetString());
        Assert.Equal(BeaconTokens.Dark.PrimaryInk, dark.GetProperty("primaryInk").GetString());
        Assert.Equal(BeaconTokens.Dark.Accent, dark.GetProperty("accent").GetString());
        Assert.Equal(BeaconTokens.Dark.AccentGlow, dark.GetProperty("accentGlow").GetString());
        Assert.Equal(BeaconTokens.Dark.AccentSoft, dark.GetProperty("accentSoft").GetString());
        Assert.Equal(BeaconTokens.Dark.AccentInk, dark.GetProperty("accentInk").GetString());
        Assert.Equal(BeaconTokens.Dark.TextPrimary, dark.GetProperty("textPrimary").GetString());
        Assert.Equal(BeaconTokens.Dark.TextSecondary, dark.GetProperty("textSecondary").GetString());
        Assert.Equal(BeaconTokens.Dark.TextMuted, dark.GetProperty("textMuted").GetString());
        Assert.Equal(BeaconTokens.Dark.Hairline, dark.GetProperty("hairline").GetString());
        Assert.Equal(BeaconTokens.Dark.SpecularRim, dark.GetProperty("specularRim").GetString());
    }

    [Fact]
    public void GeneratedLightTokensMatchJson()
    {
        using var doc = LoadTokensJson(FindRepoRoot());
        var light = doc.RootElement.GetProperty("light");

        Assert.Equal(BeaconTokens.Light.Name, light.GetProperty("name").GetString());
        Assert.Equal(BeaconTokens.Light.BgPrimary, light.GetProperty("bgPrimary").GetString());
        Assert.Equal(BeaconTokens.Light.BgElevated, light.GetProperty("bgElevated").GetString());
        Assert.Equal(BeaconTokens.Light.Surface, light.GetProperty("surface").GetString());
        Assert.Equal(BeaconTokens.Light.SurfaceMuted, light.GetProperty("surfaceMuted").GetString());
        Assert.Equal(BeaconTokens.Light.Primary, light.GetProperty("primary").GetString());
        Assert.Equal(BeaconTokens.Light.PrimaryInk, light.GetProperty("primaryInk").GetString());
        Assert.Equal(BeaconTokens.Light.Accent, light.GetProperty("accent").GetString());
        Assert.Equal(BeaconTokens.Light.AccentGlow, light.GetProperty("accentGlow").GetString());
        Assert.Equal(BeaconTokens.Light.AccentSoft, light.GetProperty("accentSoft").GetString());
        Assert.Equal(BeaconTokens.Light.AccentInk, light.GetProperty("accentInk").GetString());
        Assert.Equal(BeaconTokens.Light.TextPrimary, light.GetProperty("textPrimary").GetString());
        Assert.Equal(BeaconTokens.Light.TextSecondary, light.GetProperty("textSecondary").GetString());
        Assert.Equal(BeaconTokens.Light.TextMuted, light.GetProperty("textMuted").GetString());
        Assert.Equal(BeaconTokens.Light.Hairline, light.GetProperty("hairline").GetString());
        Assert.Equal(BeaconTokens.Light.SpecularRim, light.GetProperty("specularRim").GetString());
    }

    [Fact]
    public void ThemeXamlDarkColorsMatchJson()
    {
        var repoRoot = FindRepoRoot();
        using var doc = LoadTokensJson(repoRoot);
        var dark = doc.RootElement.GetProperty("dark");
        var semantic = doc.RootElement.GetProperty("semantic");
        var xaml = LoadThemeXamlColors(repoRoot);

        Assert.Equal(dark.GetProperty("bgPrimary").GetString(), xaml["BackgroundColor"]);
        Assert.Equal(dark.GetProperty("bgElevated").GetString(), xaml["ElevatedColor"]);
        Assert.Equal(dark.GetProperty("surface").GetString(), xaml["SurfaceColor"]);
        Assert.Equal(dark.GetProperty("surfaceMuted").GetString(), xaml["SurfaceVariantColor"]);
        Assert.Equal(dark.GetProperty("textPrimary").GetString(), xaml["TextColor"]);
        Assert.Equal(dark.GetProperty("textSecondary").GetString(), xaml["MutedColor"]);
        Assert.Equal(dark.GetProperty("primary").GetString(), xaml["PrimaryColor"]);
        Assert.Equal(dark.GetProperty("primaryInk").GetString(), xaml["PrimaryInkColor"]);
        Assert.Equal(dark.GetProperty("accent").GetString(), xaml["AccentColor"]);
        Assert.Equal(dark.GetProperty("accentGlow").GetString(), xaml["AccentHoverColor"]);
        Assert.Equal(dark.GetProperty("accentSoft").GetString(), xaml["AccentSoftColor"]);
        Assert.Equal(dark.GetProperty("accentInk").GetString(), xaml["AccentInkColor"]);
        Assert.Equal(dark.GetProperty("accent").GetString(), xaml["WindowsColor"]);
        Assert.Equal(dark.GetProperty("hairline").GetString(), xaml["LineColor"]);
        Assert.Equal(dark.GetProperty("specularRim").GetString(), xaml["SpecularRimColor"]);

        Assert.Equal(semantic.GetProperty("success").GetString(), xaml["GoodColor"]);
        Assert.Equal(semantic.GetProperty("warning").GetString(), xaml["WarnColor"]);
        Assert.Equal(semantic.GetProperty("danger").GetString(), xaml["ErrorColor"]);
    }
}
