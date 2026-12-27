
import { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import './RestaurantMenu.css'

function RestaurantMenu() {
  const { id } = useParams()
  const navigate = useNavigate()

  const [foodItems, setFoodItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [cart, setCart] = useState([])
  const [address, setAddress] = useState('')
  const [placingOrder, setPlacingOrder] = useState(false)

  // Fetch restaurant menu
  useEffect(() => {
    fetch(`http://localhost:8080/api/food-items/restaurant/${id}`)
      .then(response => {
        if (!response.ok) throw new Error('Menu loading failed')
        return response.json()
      })
      .then(data => setFoodItems(data))
      .catch(error => console.error(error))
      .finally(() => setLoading(false))
  }, [id])

  // Add food to cart
  function addToCart(item) {
    setCart(previousCart => {
      const existing = previousCart.find(food => food.id === item.id)

      if (existing) {
        return previousCart.map(food =>
          food.id === item.id
            ? { ...food, quantity: food.quantity + 1 }
            : food
        )
      }

      return [...previousCart, { ...item, quantity: 1 }]
    })
  }

  // Remove food from cart
  function removeFromCart(itemId) {
    setCart(previousCart =>
      previousCart
        .map(food =>
          food.id === itemId
            ? { ...food, quantity: food.quantity - 1 }
            : food
        )
        .filter(food => food.quantity > 0)
    )
  }

  // Calculate total
  const total = cart.reduce(
    (sum, food) => sum + food.price * food.quantity,
    0
  )

  // Calculate total items
  const itemCount = cart.reduce(
    (sum, food) => sum + food.quantity,
    0
  )

  // Place order
  async function placeOrder() {
    if (!address.trim()) {
      alert('Please enter your delivery address')
      return
    }

    if (cart.length === 0) {
      alert('Your cart is empty')
      return
    }

    setPlacingOrder(true)

    try {
      const response = await fetch('http://localhost:8080/api/orders', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          customerId: 1,
          restaurant: {
            id: Number(id)
          },
          total: total,
          deliveryAddress: address.trim()
        })
      })

      if (!response.ok) {
        const errorText = await response.text()
        throw new Error(errorText || 'Order placement failed')
      }

      const order = await response.json()

      alert(`Order placed successfully! Your Order ID is: ${order.id}`)

      setCart([])
      setAddress('')

    } catch (error) {
      console.error('Order Error:', error)
      alert('Unable to place order: ' + error.message)
    } finally {
      setPlacingOrder(false)
    }
  }

  return (
    <div className="menu-page">

      {/* Navbar */}
      <nav className="menu-navbar">
        <h2 onClick={() => navigate('/')}>🍅 TomatoLive</h2>
        <button onClick={() => navigate('/')}>
          ← Home
        </button>
      </nav>

      {/* Heading */}
      <section className="menu-heading">
        <p>FRESH FOOD • FAST DELIVERY</p>
        <h1>Explore Our Menu 🍕</h1>
        <span>
          Choose your favourites and add them to your cart.
        </span>
      </section>

      <main className="menu-content">

        {/* Food Items */}
        <section className="food-section">
          <h2>Popular Items</h2>

          {loading ? (
            <p>Loading menu...</p>
          ) : foodItems.length === 0 ? (
            <p>No food items available.</p>
          ) : (
            <div className="food-grid">
              {foodItems.map(item => {
                const cartItem = cart.find(
                  food => food.id === item.id
                )

                return (
                  <div className="food-card" key={item.id}>

                    <div className="food-image">
                      🍕
                    </div>

                    <div className="food-details">
                      <h3>{item.name}</h3>
                      <p>{item.description}</p>

                      <div className="food-bottom">
                        <strong>₹{item.price}</strong>

                        {item.available ? (
                          cartItem ? (
                            <div className="quantity-control">
                              <button
                                onClick={() => removeFromCart(item.id)}
                              >
                                −
                              </button>

                              <span>{cartItem.quantity}</span>

                              <button
                                onClick={() => addToCart(item)}
                              >
                                +
                              </button>
                            </div>
                          ) : (
                            <button
                              className="add-button"
                              onClick={() => addToCart(item)}
                            >
                              + Add
                            </button>
                          )
                        ) : (
                          <span>Unavailable</span>
                        )}
                      </div>
                    </div>

                  </div>
                )
              })}
            </div>
          )}
        </section>

        {/* Cart */}
        <aside className="cart-panel">

          <h2>🛒 Your Cart</h2>
          <p>{itemCount} items</p>

          {cart.length === 0 ? (
            <p className="empty-cart">
              Your cart is empty. Add something delicious!
            </p>
          ) : (
            cart.map(food => (
              <div className="cart-item" key={food.id}>

                <div>
                  <strong>{food.name}</strong>
                  <p>
                    ₹{food.price} × {food.quantity}
                  </p>
                </div>

                <strong>
                  ₹{food.price * food.quantity}
                </strong>

              </div>
            ))
          )}

          {/* Total */}
          <div className="cart-total">
            <span>Total</span>
            <strong>₹{total.toFixed(2)}</strong>
          </div>

          {/* Delivery Address */}
          <input
            type="text"
            placeholder="Enter delivery address"
            value={address}
            onChange={e => setAddress(e.target.value)}
            className="delivery-address"
          />

          {/* Checkout */}
          <button
            className="checkout-button"
            disabled={cart.length === 0 || placingOrder}
            onClick={placeOrder}
          >
            {placingOrder
              ? 'Placing Order...'
              : 'Place Order →'}
          </button>

        </aside>

      </main>
    </div>
  )
}

export default RestaurantMenu
