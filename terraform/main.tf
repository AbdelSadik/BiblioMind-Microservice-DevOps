terraform {
  required_providers {
    azurerm = { source = "hashicorp/azurerm", version = "~> 4.0" }
  }
  backend "azurerm" {
    resource_group_name = "rg-tfstate"
    container_name      = "tfstate"
    key                 = "bibliomind.tfstate"
  }
}
provider "azurerm" {
  features {}
}
module "server" {
  source         = "./modules/server"
  name           = "bibliomind"
  location       = var.location
  vm_size        = var.vm_size
  ssh_public_key = file(pathexpand("~/.ssh/id_rsa.pub"))
}
variable "location" { default = "francecentral" }
variable "vm_size" { default = "Standard_B4s_v2" }
output "public_ip" { value = module.server.public_ip }
