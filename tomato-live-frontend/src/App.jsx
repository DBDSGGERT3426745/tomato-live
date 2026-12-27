
import { useEffect, useState } from 'react'
import { Routes, Route, useNavigate } from 'react-router-dom'
import './App.css'
import RestaurantMenu from './RestaurantMenu'

function Home() {
  const [restaurants, setRestaurants] = useState([])
  const [loading, setLoading] = useState(true)
  const navigate = useNavigate()

  useEffect(() => {
    fetch('http://localhost:8080/api/restaurants')
      .then(response => {
        if (!response.ok) throw new Error('Failed to load restaurants')
        return response.json()
      })
      .then(data => setRestaurants(data))
      .catch(error => console.error(error))
      .finally(() => setLoading(false))
  }, [])

  return (
    <div className="app">
      <nav className="navbar">
        <div className="logo">🍅 Tomato<span>Live</span></div>
        <div className="nav-location">
          📍 Delivering to <b>Your Location</b>
        </div>
        <div className="nav-actions">
          <button>Login</button>
          <button className="cart-btn">🛒 Cart</button>
        </div>
      </nav>

      <section className="hero">
        <div className="hero-content">
          <p className="tagline">FRESH FOOD. FAST DELIVERY.</p>
          <h1>Cravings? We've got you <span>covered.</span></h1>
          <p>
            Discover the best restaurants around you and get your favourites delivered fresh.
          </p>
          <button
            className="explore-btn"
            onClick={() => document.getElementById('restaurants').scrollIntoView({ behavior: 'smooth' })}
          >
            Explore Restaurants →
          </button>
        </div>
        <div className="hero-emoji">🍕🍔🍟</div>
      </section>

      <main id="restaurants" className="restaurant-section">
        <p className="section-tag">EXPLORE</p>
        <h2>Restaurants near you</h2>
        <p className="section-subtitle">
          Discover delicious food from your favourite places.
        </p>

        {loading ? (
          <p>Loading restaurants...</p>
        ) : restaurants.length === 0 ? (
          <p>No restaurants available right now.</p>
        ) : (
          <div className="restaurant-grid">
            {restaurants.map(restaurant => (
              <div
                className="restaurant-card"
                key={restaurant.id}
                onClick={() => navigate(`/restaurant/${restaurant.id}`)}
              >
                <div className="restaurant-image">🍽️</div>
                <div className="restaurant-info">
                  <h3>{restaurant.name}</h3>
                  <p>{restaurant.address || 'Delicious food awaits you'}</p>
                  <button className="menu-btn">
                    Explore Menu →
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </main>

      <footer>
        <div className="logo">🍅 Tomato<span>Live</span></div>
        <p>Good food. Great mood. Delivered live.</p>
        <p>© 2026 Tomato Live</p>
      </footer>
    </div>
  )
}

function App() {
  return (
    <Routes>
      <Route path="/" element={<Home />} />
      <Route path="/restaurant/:id" element={<RestaurantMenu />} />
    </Routes>
  )
}

export default App
