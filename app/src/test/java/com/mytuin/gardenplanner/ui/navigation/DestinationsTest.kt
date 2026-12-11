package com.mytuin.gardenplanner.ui.navigation

import org.junit.Assert
import org.junit.Test

class DestinationsTest {
    @Test
    fun `all contains the five V1 destinations in specification order`() {
        val routes = Destination.all.map { it.route }
        Assert.assertEquals(
            listOf("home", "garden", "plants", "planner", "inbox"),
            routes,
        )
    }

    @Test
    fun `routes are unique`() {
        val routes = Destination.all.map { it.route }
        Assert.assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun `label resources are unique`() {
        val labels = Destination.all.map { it.labelRes }
        Assert.assertEquals(labels.size, labels.toSet().size)
    }

    @Test
    fun `routes encode special characters and omit blank optional arguments`() {
        Assert.assertEquals("create_growing_space", Routes.createGrowingSpace(null))
        Assert.assertEquals("create_growing_space", Routes.createGrowingSpace("   "))
        Assert.assertEquals(
            "create_growing_space?gardenId=garden%201%2Fa%3Fb%3Dc",
            Routes.createGrowingSpace("garden 1/a?b=c"),
        )
        Assert.assertEquals("plant_detail/id%2F1", Routes.plantDetail("id/1", "  "))
        Assert.assertEquals("plant_detail/id%2F1?cultivarId=var%2B1", Routes.plantDetail("id/1", "var+1"))
        Assert.assertEquals(
            "create_plant_instance?plantId=tomato%201&coordX=1.5&coordY=2.5",
            Routes.createPlantInstance(plantId = "tomato 1", growingSpaceId = " ", coordX = 1.5, coordY = 2.5),
        )
    }
}
