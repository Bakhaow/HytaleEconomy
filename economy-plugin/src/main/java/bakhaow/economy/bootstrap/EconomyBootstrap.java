package bakhaow.economy.bootstrap;

import bakhaow.vault.api.bootstrap.PluginBootstrap;
import bakhaow.economy.util.ColorLogger;

public class EconomyBootstrap implements PluginBootstrap {
    
    private final ColorLogger logger;
    private final String version;
    
    public EconomyBootstrap(ColorLogger logger, String version) {
        this.logger = logger;
        this.version = version;
    }
    
    @Override
    public String getName() {
        return "Economy";
    }
    
    @Override
    public String getVersion() {
        return version;
    }
    
    @Override
    public String getMinimumVaultVersion() {
        return "1.0.0";
    }
    
    @Override
    public boolean needsUpdate() {
        // TODO: Check update server
        return false;
    }
    
    @Override
    public boolean bootstrap() {
        logger.info("Checking dependencies...");
        
        // Check Vault
        // TODO: Implement Vault check
        
        logger.info("Loading configuration...");
        // Config loaded in main plugin
        
        logger.info("Initializing storage...");
        // Storage via Vault
        
        return true;
    }
    
    @Override
    public void handleUpdate() {
        logger.warning("Update available for Economy plugin");
        logger.info("Download: https://github.com/bakhaow/economy/releases/latest");
    }
}

