locals {
  name_prefix = "mekano-registry"

  common_tags = {
    Project     = "mekano-registry-database"
    Service     = "registry"
    Environment = var.environment
    ManagedBy   = "terraform"
  }
}
