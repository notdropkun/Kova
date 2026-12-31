using OrbitPC.Config;
using Xunit;

namespace OrbitPC.Tests;

public class AutostartTests
{
    [Fact]
    public void BuildCommandQuotesThePathAndPassesTray()
    {
        Assert.Equal(
            "\"C:\\Program Files\\Kova\\Kova.exe\" --tray",
            Autostart.BuildCommand("C:\\Program Files\\Kova\\Kova.exe"));
    }
}
